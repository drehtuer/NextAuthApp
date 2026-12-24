package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFiles
import de.drehtuer.nextauth.domain.vault.testFolder
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The app ends before or after every single step that changes something on the phone or the server. */
class InterruptedSyncTest {
    private class EndOfApp : Error()

    private val hash = PassphraseHash.of("the passphrase")
    private val vault = Vault(listOf(testFolder("NextAuth", parent = null)), emptyList())

    /** Counts the steps, and ends the app at the one with the number [endsAt]. */
    private var steps = 0
    private var endsAt = Int.MAX_VALUE

    private fun step() {
        if (steps++ == endsAt) throw EndOfApp()
    }

    private fun <T> stepsAround(action: () -> T): T {
        step()
        return action().also { step() }
    }

    /** Prepares a phone and another one with [prepare], ends the cycle of the first at each step, and repeats it. */
    private fun testEveryStep(expected: Set<String>, prepare: suspend (SyncTestDevice, SyncTestDevice) -> Unit) {
        endsAt = 0
        var wasInterrupted: Boolean
        do {
            wasInterrupted = false
            runTest { wasInterrupted = testInterruption(expected, prepare) }
            endsAt++
        } while (wasInterrupted)
        assertTrue(endsAt > 4, "Only $endsAt steps")
    }

    private suspend fun TestScope.testInterruption(
        expected: Set<String>,
        prepare: suspend (SyncTestDevice, SyncTestDevice) -> Unit,
    ): Boolean {
        val codec = FakeVaultCodec()
        val remote = FakeVaultRemote()
        val (phone, other) = List(2) { SyncTestDevice(this, codec, remote, hash).also { it.create(vault) } }
        phone.sync()
        other.sync()
        prepare(phone, other)

        val files = phone.files
        phone.filesOfApp = object : VaultFiles by files {
            override fun replace(file: ByteArray) = stepsAround { files.replace(file) }

            override fun restorePrevious() = stepsAround { files.restorePrevious() }
        }
        val syncStore = phone.syncStore
        phone.syncStoreOfApp = object : SyncStore by syncStore {
            override fun save(data: SyncData) = stepsAround { syncStore.save(data) }
        }
        steps = 0
        phone.open()
        remote.beforeRequest = { step() }
        remote.afterRequest = { step() }
        val wasInterrupted = try {
            phone.sync()
            false
        } catch (_: EndOfApp) {
            true
        }
        remote.beforeRequest = {}
        remote.afterRequest = {}
        val interruptedAt = endsAt
        endsAt = Int.MAX_VALUE
        phone.open()
        for (device in listOf(phone, other, phone)) {
            val outcome = device.sync()
            val needsPassphrase = device == other && outcome == SyncOutcome.PassphraseNeeded(rejected = false)
            val last = if (needsPassphrase) device.sync(SyncRequest(passphrase = phone.hash)) else outcome
            assertEquals(SyncOutcome.Done, last, "Ended at step $interruptedAt")
        }
        assertEquals(emptyList(), phone.syncStore.data?.previousHashes)
        val onServer = (codec.decode(checkNotNull(remote.file), phone.hash) as DecodeResult.Opened).vault
        for (providers in listOf(onServer.providers(), phone.providers(), other.providers())) {
            assertEquals(expected, providers, "Ended at step $interruptedAt")
        }
        assertContentEquals(phone.files.vault, other.files.vault)
        endsAt = interruptedAt
        return wasInterrupted
    }

    @Test
    fun `an upload`() = testEveryStep(setOf("Here")) { phone, _ -> phone.add("Here") }

    @Test
    fun `a download`() = testEveryStep(setOf("There")) { _, other ->
        other.add("There")
        other.sync()
    }

    @Test
    fun `a merge`() = testEveryStep(setOf("Here", "There")) { phone, other ->
        phone.add("Here")
        other.add("There")
        other.sync()
    }

    @Test
    fun `a merge after the passphrase was changed on this phone`() = testEveryStep(setOf("There")) { phone, other ->
        phone.changePassphrase(PassphraseHash.of("the new passphrase"))
        other.add("There")
        other.sync()
    }

    @Test
    fun `restoring the previous copy`() = testEveryStep(setOf("First", "Second", "There")) { phone, other ->
        phone.add("First")
        phone.add("Second")
        phone.sync()
        other.sync()
        other.add("There")
        other.sync()
        phone.files.vault = null
    }
}
