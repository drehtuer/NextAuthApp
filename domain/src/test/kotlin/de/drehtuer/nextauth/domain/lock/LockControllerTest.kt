package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class LockControllerTest {
    private val codec = FakeVaultCodec()
    private val files = FakeVaultFiles()
    private val access = VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys())
    private val controller by lazy {
        val store = VaultStore(codec, files, Dispatchers.Unconfined)
        val opener = VaultOpener(store, access, SyncRecords(FakeSyncStore()))
        LockController(store, opener, LockState.start(files.exists(), access.quickUnlock()), now = { TEST_TIME })
    }
    private val hash = PassphraseHash.of(PASSPHRASE)

    @Test
    fun `creates an empty vault that opens with the passphrase`() = runTest {
        assertEquals(FirstVaultResult.Stored, controller.create(PASSPHRASE))
        assertEquals(LockState.Unlocked(QuickUnlock(QuickUnlockMethod.NONE)), controller.state.value)
        val vault = controller.session.value?.vault?.value
        assertEquals(emptyList(), vault?.entries)
        assertEquals(TEST_TIME, vault?.topLevel?.created)
        assertEquals(vault, assertOpens())
    }

    @Test
    fun `opens a file from elsewhere and stores its content`() = runTest {
        val vault = testVault()
        assertEquals(FirstVaultResult.Stored, controller.openFile(codec.encode(vault, hash), PASSPHRASE))
        assertEquals(vault, controller.session.value?.vault?.value)
        assertEquals(vault, assertOpens())
    }

    @Test
    fun `does not use a file that cannot be opened`() = runTest {
        val file = codec.encode(testVault(), hash)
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
        files.failure = StoreResult.STORAGE_FULL
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = true), controller.create(PASSPHRASE))
        files.failure = StoreResult.FAILED
        assertEquals(
            FirstVaultResult.NotSaved(isStorageFull = false),
            controller.openFile(codec.encode(testVault(), hash), PASSPHRASE),
        )
        assertNoVault()
    }

    @Test
    fun `never replaces a vault`() = runTest {
        val file = codec.encode(testVault(), hash)
        files.vault = file
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = false), controller.create("another passphrase"))
        assertEquals(FirstVaultResult.NotSaved(isStorageFull = false), controller.openFile(file, PASSPHRASE))
        assertContentEquals(file, files.vault)
        assertNull(controller.session.value)
    }

    private fun assertOpens() = (codec.decode(checkNotNull(files.vault), hash) as DecodeResult.Opened).vault

    private fun assertNoVault() {
        assertEquals(LockState.NoVault, controller.state.value)
        assertNull(controller.session.value)
        assertNull(files.vault)
    }

    private companion object {
        const val PASSPHRASE = "a long passphrase"
    }
}
