package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testFolder
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The passphrase was changed on this phone, and the server still has the vault with the previous one. */
class PassphraseSyncTest {
    private val codec = FakeVaultCodec()
    private val remote = FakeVaultRemote()
    private val hash = PassphraseHash.of("the old passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")
    private val newestHash = PassphraseHash.of("the newest passphrase")
    private val vault = Vault(listOf(testFolder("NextAuth", parent = null)), emptyList())

    private suspend fun TestScope.twoDevices() = List(2) {
        SyncTestDevice(this, codec, remote, hash).also {
            it.create(vault)
            assertEquals(SyncOutcome.Done, it.sync())
        }
    }

    private fun onServer(hash: PassphraseHash) =
        assertIs<DecodeResult.Opened>(codec.decode(checkNotNull(remote.file), hash)).vault.providers()

    private fun SyncTestDevice.previousHashes(hash: PassphraseHash) = syncStore.data?.previousHashes(hash)

    @Test
    fun `the new version of another device is merged without asking, and uploaded with the new passphrase`() = runTest {
        for (restart in listOf(false, true)) {
            remote.put(null)
            val (a, b) = twoDevices()
            a.changePassphrase(newHash)
            b.add("From B")
            b.sync()
            if (restart) a.open()
            assertEquals(SyncOutcome.Done, a.sync())
            assertEquals(setOf("From B"), onServer(newHash))
            assertEquals(setOf("From B"), a.providers())
            assertEquals(emptyList(), a.syncStore.data?.previousHashes)

            assertEquals(SyncOutcome.PassphraseNeeded(false), b.sync())
            assertEquals(SyncOutcome.Done, b.sync(SyncRequest(passphrase = newHash)))
            assertEquals(emptyList(), b.syncStore.data?.previousHashes)
        }
    }

    @Test
    fun `it also works after several changes of the passphrase`() = runTest {
        val (a, b) = twoDevices()
        a.changePassphrase(newHash)
        a.changePassphrase(newestHash)
        a.open()
        assertEquals(hash, a.previousHashes(newestHash)?.first())
        b.add("From B")
        b.sync()
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(setOf("From B"), onServer(newestHash))
    }

    @Test
    fun `the previous hash can be read only with the new passphrase, and is deleted after the upload`() = runTest {
        val (phone) = twoDevices()
        phone.changePassphrase(newHash)
        assertEquals(listOf(hash), phone.previousHashes(newHash))
        assertEquals(emptyList(), phone.previousHashes(hash))
        val stored = checkNotNull(phone.syncStore.data).previousHashes.single()
        assertNull(decrypt(stored, SecretBytes(newHash.toByteArray())))
        assertEquals(false, hash.toByteArray().toHexString() in stored.toByteArray().toHexString())

        remote.problem = RemoteProblem.UNREACHABLE
        phone.sync()
        assertEquals(listOf(hash), phone.previousHashes(newHash))
        remote.problem = null
        phone.sync()
        assertEquals(emptyList(), phone.syncStore.data?.previousHashes)
    }

    @Test
    fun `a change during the upload keeps the passphrase of the uploaded version`() = runTest {
        val (a, b) = twoDevices()
        a.changePassphrase(newHash)
        remote.beforeRequest = {
            if (it == "upload") {
                remote.beforeRequest = {}
                a.changePassphrase(newestHash)
            }
        }
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(setOf(), onServer(newHash))
        assertEquals(newHash, a.previousHashes(newestHash)?.last())
        b.sync(SyncRequest(passphrase = newHash))
        b.add("From B")
        b.sync()
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(setOf("From B"), onServer(newestHash))
    }

    @Test
    fun `nothing is kept if the vault was never synchronised or the change fails`() = runTest {
        val phone = SyncTestDevice(this, codec, remote, hash).also { it.create(vault) }
        phone.changePassphrase(newHash)
        assertEquals(emptyList(), phone.syncStore.data?.previousHashes)
        phone.sync()
        phone.files.failure = StoreResult.FAILED
        assertEquals(ChangeResult.FAILED, phone.session.changePassphrase(newHash, newestHash))
        assertEquals(emptyList(), phone.syncStore.data?.previousHashes)
        phone.files.failure = null
        phone.syncStore.fails = true
        assertEquals(ChangeResult.FAILED, phone.session.changePassphrase(newHash, newestHash))
        phone.syncStore.data = null
        phone.records.keepOnly(newHash)
        assertEquals(true, phone.records.add(newHash, newestHash))
        assertNull(phone.syncStore.data)
    }

    @Test
    fun `what an interrupted change left is deleted when the vault is opened`() = runTest {
        val (phone) = twoDevices()
        phone.records.add(hash, newHash)
        phone.open()
        assertEquals(emptyList(), phone.syncStore.data?.previousHashes)
    }
}
