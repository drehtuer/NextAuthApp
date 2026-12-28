package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.RemovableData
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.lock.VaultRemoval
import de.drehtuer.nextauth.domain.nextcloud.FakeLoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.sync.NextcloudConnection
import de.drehtuer.nextauth.domain.sync.PhoneStorage
import de.drehtuer.nextauth.domain.sync.SyncController
import de.drehtuer.nextauth.domain.sync.SyncData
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Removing the vault, the settings and the connection with the real files, ended or failing at every step. */
class RemoveVaultTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val codec = FakeVaultCodec()
    private val keys = FakeQuickUnlockKeys()
    private val cipher = FakeSecretCipher()
    private val hash = PassphraseHash.of("the passphrase")

    private inner class App(directory: File, operations: FileOperations = StorageOperations) {
        val files = PrivateVaultFiles(directory, operations)
        val store = VaultStore(codec, files, Dispatchers.Unconfined)
        val access = VaultAccess(PrivateAccessStore(directory, operations), keys)
        val settings = AppSettings(PrivateSettingsStore(directory, operations))
        val sync = PrivateSyncStore(directory, operations)
        val credentials = PrivateCredentialStore(directory, cipher, operations)
        val opener = VaultOpener(store, access, SyncRecords(sync))
        private val connection = NextcloudConnection(
            PhoneStorage(files, store, opener, sync, credentials),
            FakeLoginFlowService(),
            SyncController({ _, _ -> error("The app is locked") }, CoroutineScope(Dispatchers.Unconfined), true),
            Dispatchers.Unconfined,
        )
        val removal = VaultRemoval(store, access, listOf(settings, RemovableData(connection::disconnect)))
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
            assertEquals(ALL_FILES, directory.list()?.toSet())
            val operations = FailingOperations(step, failure)
            val removed = runCatching { App(directory, operations).removal.remove() }.getOrDefault(false)
            assertEquals(!operations.failed, removed, "step $step")

            val app = App(directory)
            if (app.files.exists()) {
                assertIs<OpenResult.Opened>(app.opener.open(hash), "step $step")
            }
            assertTrue(app.removal.remove())
            assertEquals(emptyList(), directory.list()?.toList(), "step $step")
            assertEquals(emptySet(), keys.methods, "step $step")
            assertTrue(cipher.isDeleted, "step $step")
        } while (operations.failed)
        assertTrue(step > MIN_STEPS, "$step steps")
    }

    private suspend fun newVault(): File = folder.newFolder().also { directory ->
        val app = App(directory)
        repeat(2) { app.store.save(testVault(), hash) }
        app.access.choose(QuickUnlockInput.Pin("123456"), hash)
        assertTrue(app.settings.update { it.copy() })
        assertTrue(app.credentials.save(TEST_ACCOUNT))
        assertTrue(app.sync.save(SyncData(RemotePath.DEFAULT)))
        cipher.isDeleted = false
    }

    private companion object {
        val ALL_FILES = setOf("auth.kdbx", "auth.kdbx.previous", "access", "settings", "account", "sync")

        /** At least one for each file. */
        val MIN_STEPS = ALL_FILES.size
    }
}
