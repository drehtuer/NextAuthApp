package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import org.junit.jupiter.api.Test

class PassphraseHashTest {
    private val hash = PassphraseHash.of("abc")

    @Test
    fun `it is the SHA-256 of the passphrase in UTF-8`() {
        // FIPS 180-2, appendix B.1
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hash.toByteArray().toHexString(),
        )
        assertNotEquals(PassphraseHash.of("a"), PassphraseHash.of("ä"))
    }

    @Test
    fun `it can be stored and restored`() {
        val restored = PassphraseHash(hash.toByteArray())
        assertEquals(hash, restored)
        assertEquals(hash.hashCode(), restored.hashCode())
        assertNotEquals<Any>(hash, "abc")
    }

    @Test
    fun `it does not change with the arrays it was created from or returned`() {
        val bytes = ByteArray(32)
        val hash = PassphraseHash(bytes)
        bytes[0] = 1
        hash.toByteArray()[1] = 1
        assertContentEquals(ByteArray(32), hash.toByteArray())
    }

    @Test
    fun `another length is rejected`() {
        assertFailsWith<IllegalArgumentException> { PassphraseHash(ByteArray(31)) }
    }

    @Test
    fun `the text form does not contain it`() {
        assertEquals("PassphraseHash(hidden)", hash.toString())
    }
}
