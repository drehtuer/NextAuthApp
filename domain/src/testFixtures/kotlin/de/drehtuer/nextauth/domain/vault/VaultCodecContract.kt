package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertEquals
import kotlin.test.assertIs
import org.junit.jupiter.api.Test

/** What every [VaultCodec] has to do. */
abstract class VaultCodecContract {
    protected abstract val codec: VaultCodec

    protected val hash = PassphraseHash.of("correct horse battery staple")

    @Test
    fun `decoding returns the vault that was encoded`() {
        val vault = testVault()
        assertEquals(vault, open(codec.encode(vault, hash)).withoutOpaqueData())
    }

    @Test
    fun `an empty vault is encoded and decoded`() {
        val vault = Vault.empty(testVault().topLevel.id, TEST_TIME)
        assertEquals(vault, open(codec.encode(vault, hash)).withoutOpaqueData())
    }

    @Test
    fun `saving an opened vault without a change keeps everything, also what the app does not know`() {
        val opened = open(codec.encode(testVault(), hash))
        assertEquals(opened, open(codec.encode(opened, hash)))
    }

    @Test
    fun `another passphrase does not open the vault`() {
        val file = codec.encode(testVault(), hash)
        assertFails(DecodeProblem.WRONG_PASSPHRASE, file, PassphraseHash.of("another passphrase"))
    }

    @Test
    fun `a file that is something else is recognised`() {
        for (text in listOf("", "a", "a text that is longer than the header of any vault".repeat(10))) {
            assertFails(DecodeProblem.UNKNOWN_FORMAT, text.encodeToByteArray())
        }
    }

    @Test
    fun `an incomplete file is damaged`() {
        val file = codec.encode(testVault(), hash)
        assertFails(DecodeProblem.DAMAGED, file.copyOf(file.size / 2))
        assertFails(DecodeProblem.DAMAGED, file.copyOf(file.size - 1))
    }

    protected fun assertFails(problem: DecodeProblem, file: ByteArray, hash: PassphraseHash = this.hash) =
        assertEquals(DecodeResult.Failed(problem), codec.decode(file, hash))

    protected fun open(file: ByteArray): Vault = assertIs<DecodeResult.Opened>(codec.decode(file, hash)).vault
}
