package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.ChangeResult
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

/** Changing the passphrase with the real files, ended or failing at every step. */
class ChangePassphraseTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val oldHash = PassphraseHash.of("the old passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")
    private val pin = QuickUnlockInput.Pin("123456")
    private val codec = FakeVaultCodec()
    private val keys = FakeQuickUnlockKeys()

    /** The app after a start. */
    private inner class App(directory: File, operations: FileOperations = StorageOperations) {
        val access = VaultAccess(PrivateAccessStore(directory, operations), keys)
        val store = VaultStore(codec, PrivateVaultFiles(directory, operations), Dispatchers.Unconfined)
        val opener = VaultOpener(store, access, SyncRecords(FakeSyncStore()))
    }

    @Test
    fun `when the app ends at any step, one passphrase opens the vault and the PIN works with it`() = runTest {
        val found = mutableSetOf<PassphraseHash>()
        var step = 0
        do {
            step++
            val directory = newVault()
            val operations = FailingOperations(step) { Interruption() }
            // The first steps belong to opening the vault, which saves that the PIN was right.
            val interruption = runCatching { changePassphrase(directory, operations) }.exceptionOrNull()
            assertTrue(interruption == null || interruption is Interruption, "$interruption")

            found += assertUsable(directory, "step $step")
        } while (interruption != null)
        assertTrue(step > MIN_STEPS, "$step steps")
        assertEquals(setOf(oldHash, newHash), found)
    }

    @Test
    fun `when a step fails, the reported passphrase opens the vault and the PIN works with it`() = runTest {
        var step = 0
        do {
            step++
            val directory = newVault()
            val operations = FailingOperations(step) { IOException() }
            val result = changePassphrase(directory, operations)
            val expected = if (result == ChangeResult.SAVED) newHash else oldHash
            assertEquals(expected, assertUsable(directory, "step $step"), "step $step")
        } while (operations.failed)
        assertTrue(step > MIN_STEPS, "$step steps")
    }

    private suspend fun newVault(): File = folder.newFolder().also { directory ->
        val app = App(directory)
        app.store.save(testVault(), oldHash)
        app.store.save(testVault(), oldHash)
        app.access.choose(pin, oldHash)
    }

    private suspend fun changePassphrase(directory: File, operations: FileOperations): ChangeResult {
        val opened = App(directory, operations).opener.open(oldHash)
        return assertIs<OpenResult.Opened>(opened).session.changePassphrase(oldHash, newHash)
    }

    /** Unlocks with the PIN and with the passphrase. Returns the hash that opens the vault. */
    private suspend fun assertUsable(directory: File, step: String): PassphraseHash {
        val accepted = assertIs<AccessResult.Accepted>(App(directory).access.unlock(pin), step)
        assertIs<OpenResult.Opened>(App(directory).opener.open(accepted.hashes), step)

        // Now the PIN gives only the hash that opened the vault, and no other passphrase opens it.
        val hash = assertIs<AccessResult.Accepted>(App(directory).access.unlock(pin), step).hashes.single()
        val opening = listOf(oldHash, newHash).filter { App(directory).opener.open(it) is OpenResult.Opened }
        assertEquals(listOf(hash), opening, step)
        return hash
    }

    private companion object {
        const val MIN_STEPS = 10
    }
}
