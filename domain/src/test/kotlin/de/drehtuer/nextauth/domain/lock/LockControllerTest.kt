package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Creating the first vault, or opening it from elsewhere. Unlocking is in [UnlockTest]. */
class LockControllerTest {
    private val phone = FakePhone()
    private val controller by lazy { phone.Process().lock }
    private val hash = PassphraseHash.of(PASSPHRASE)

    @Test
    fun `creates an empty vault that opens with the passphrase`() = runTest {
        assertEquals(FirstVaultResult.Stored, controller.create(PASSPHRASE))
        assertEquals(LockState.Unlocked(QuickUnlock(QuickUnlockMethod.NONE)), controller.state.value)
        val vault = controller.session.value?.vault?.value
        assertEquals(emptyList(), vault?.entries)
        assertEquals(TEST_TIME, vault?.topLevel?.created)
        assertEquals(vault, phone.storedVault(PASSPHRASE))
    }

    @Test
    fun `opens a file from elsewhere and stores its content`() = runTest {
        val vault = testVault()
        assertEquals(FirstVaultResult.Stored, controller.openFile(phone.codec.encode(vault, hash), PASSPHRASE))
        assertEquals(vault, controller.session.value?.vault?.value)
        assertEquals(vault, phone.storedVault(PASSPHRASE))
    }

    @Test
    fun `does not use a file that cannot be opened`() = runTest {
        val file = phone.codec.encode(testVault(), hash)
        val attempts = mapOf(
            DecodeProblem.WRONG_PASSPHRASE to (file to "another passphrase"),
            DecodeProblem.UNKNOWN_FORMAT to ("a letter".encodeToByteArray() to PASSPHRASE),
            DecodeProblem.DAMAGED to (file.copyOf(file.size - 1) to PASSPHRASE),
        )
        for ((problem, attempt) in attempts) {
            assertEquals(FirstVaultResult.NotOpened(problem), controller.openFile(attempt.first, attempt.second))
        }
        assertNoVault()
    }

    @Test
    fun `without a stored vault there is no session`() = runTest {
        phone.files.failure = StoreResult.STORAGE_FULL
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = true), controller.create(PASSPHRASE))
        phone.files.failure = StoreResult.FAILED
        assertEquals(
            FirstVaultResult.NotSaved(isStorageFull = false),
            controller.openFile(phone.codec.encode(testVault(), hash), PASSPHRASE),
        )
        assertNoVault()
    }

    @Test
    fun `never replaces a vault`() = runTest {
        phone.store(testVault(), PASSPHRASE)
        val file = checkNotNull(phone.files.vault)
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = false), controller.create("another passphrase"))
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = false), controller.openFile(file, PASSPHRASE))
        assertContentEquals(file, phone.files.vault)
        assertNull(controller.session.value)
    }

    private fun assertNoVault() {
        assertEquals(LockState.NoVault, controller.state.value)
        assertNull(controller.session.value)
        assertNull(phone.files.vault)
    }

    private companion object {
        const val PASSPHRASE = "a long passphrase"
    }
}
