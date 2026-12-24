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
        val result = codec.decode(file, PassphraseHash.of("another passphrase"))
        assertEquals(DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE), result)
    }

    protected fun open(file: ByteArray): Vault = assertIs<DecodeResult.Opened>(codec.decode(file, hash)).vault
}
