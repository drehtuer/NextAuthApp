package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class VaultOpenerTest {
    private val codec = FakeVaultCodec()
    private val files = FakeVaultFiles()
    private val access = VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys())
    private val hash = PassphraseHash.of("the passphrase")
    private val otherHash = PassphraseHash.of("another passphrase")
    private val pin = QuickUnlockInput.Pin("123456")
    private val vault = testVault()

    private fun TestScope.store() = VaultStore(codec, files, StandardTestDispatcher(testScheduler))

    private fun TestScope.opener() = VaultOpener(store(), access, SyncRecords(FakeSyncStore()))

    @Test
    fun `the passphrase opens the vault and makes the PIN usable again`() = runTest {
        store().save(vault, hash)
        access.choose(pin, hash)
        repeat(5) { access.unlock(QuickUnlockInput.Pin("654321")) }
        val opened = assertIs<OpenResult.Opened>(opener().open(hash))
        assertEquals(vault, opened.session.vault.value)
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
    }

    @Test
    fun `of two hashes the right one is found, and the other is forgotten`() = runTest {
        for (right in listOf(hash, otherHash)) {
            store().save(vault, right)
            access.choose(pin, hash)
            access.add(hash, otherHash)
            val accepted = assertIs<AccessResult.Accepted>(access.unlock(pin))
            assertIs<OpenResult.Opened>(opener().open(accepted.hashes))
            assertEquals(AccessResult.Accepted(listOf(right)), access.unlock(pin))
        }
    }

    @Test
    fun `a failure keeps quick unlock as it is`() = runTest {
        access.choose(pin, hash)
        store().save(vault, hash)
        assertEquals(OpenResult.Failed(DecodeProblem.WRONG_PASSPHRASE), opener().open(otherHash))
        files.vault = null
        val hashes = listOf(hash, otherHash)
        assertEquals(OpenResult.Failed(DecodeProblem.DAMAGED), opener().open(hashes))
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
    }
}
