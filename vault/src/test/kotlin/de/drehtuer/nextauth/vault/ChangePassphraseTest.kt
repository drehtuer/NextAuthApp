package de.drehtuer.nextauth.vault

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.domain.vault.withoutOpaqueData
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Changing the passphrase with real KeePass files. */
class ChangePassphraseTest {
    private val files = FakeVaultFiles()
    private val store = VaultStore(KdbxVaultCodec(), files, Dispatchers.Default)
    private val vault = testVault()

    @Test
    fun `only the new passphrase opens the vault`() = runBlocking {
        changePassphrase()
        val opened = assertIs<DecodeResult.Opened>(store.open(PassphraseHash.of(NEW_PASSPHRASE)))
        assertEquals(vault, opened.vault.withoutOpaqueData())
        val failed = DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
        assertEquals(failed, store.open(PassphraseHash.of(PASSPHRASE)))
    }

    @Test
    @Tag("keepassxc")
    fun `KeePassXC opens it with the new passphrase only`(@TempDir directory: File) = runBlocking {
        changePassphrase()
        val file = directory.resolve("auth.kdbx").apply { writeBytes(checkNotNull(files.vault)) }
        assertContains(KeePassXc(file, NEW_PASSPHRASE).paths(), "Example")
        assertFails { KeePassXc(file, PASSPHRASE).paths() }
        Unit
    }

    private suspend fun changePassphrase() {
        store.save(vault, PassphraseHash.of(PASSPHRASE))
        assertEquals(StoreResult.STORED, store.changePassphrase(vault, PassphraseHash.of(NEW_PASSPHRASE)))
    }

    private companion object {
        const val NEW_PASSPHRASE = "a new passphrase, änd longer"
    }
}
