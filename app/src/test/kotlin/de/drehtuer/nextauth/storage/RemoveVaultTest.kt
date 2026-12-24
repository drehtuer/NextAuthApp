package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.lock.VaultRemoval
import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testVault
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Removing the vault with the real files, ended or failing at every step. */
class RemoveVaultTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val codec = FakeVaultCodec()
    private val keys = FakeQuickUnlockKeys()
    private val hash = PassphraseHash.of("the passphrase")

    private inner class App(directory: File, operations: FileOperations = StorageOperations) {
        val files = PrivateVaultFiles(directory, operations)
        val store = VaultStore(codec, files, Dispatchers.Unconfined)
        val access = VaultAccess(PrivateAccessStore(directory, operations), keys)
        val removal = VaultRemoval(store, access, emptyList())
    }

    @Test
    fun `when the app ends at any step, there is no vault or it opens with its passphrase`() =
        endAtEveryStep { Interruption() }

    @Test
    fun `when a step fails, there is no vault or it opens with its passphrase`() = endAtEveryStep { IOException() }

    private fun endAtEveryStep(failure: () -> Throwable) = runTest {
        var step = 0
        do {
            step++
            val directory = newVault()
            val operations = FailingOperations(step, failure)
            val removed = runCatching { App(directory, operations).removal.remove() }.getOrDefault(false)
            assertEquals(!operations.failed, removed, "step $step")

            val app = App(directory)
            if (app.files.exists()) {
                assertIs<OpenResult.Opened>(
                    VaultOpener(app.store, app.access, SyncRecords(FakeSyncStore())).open(hash),
                )
            }
            assertTrue(app.removal.remove())
            assertEquals(emptyList(), directory.list()?.toList(), "step $step")
            assertEquals(emptySet(), keys.methods, "step $step")
        } while (operations.failed)
        assertTrue(step > MIN_STEPS, "$step steps")
    }

    private suspend fun newVault(): File = folder.newFolder().also { directory ->
        val app = App(directory)
        repeat(2) { app.store.save(testVault(), hash) }
        app.access.choose(QuickUnlockInput.Pin("123456"), hash)
    }

    private companion object {
        const val MIN_STEPS = 5
    }
}
