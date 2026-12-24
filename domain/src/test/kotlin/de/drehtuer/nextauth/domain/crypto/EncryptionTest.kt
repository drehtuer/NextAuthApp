package de.drehtuer.nextauth.domain.crypto

import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class EncryptionTest {
    private val key = SecretBytes(ByteArray(32) { it.toByte() })
    private val otherKey = SecretBytes(ByteArray(32))
    private val content = SecretBytes("a made-up secret".encodeToByteArray())

    @Test
    fun `only the same key decrypts the content`() {
        val encrypted = encrypt(content, key)
        assertEquals(content, decrypt(encrypted, key))
        assertNull(decrypt(encrypted, otherKey))
    }

    @Test
    fun `changed or incomplete data is not decrypted`() {
        val bytes = encrypt(content, key).toByteArray()
        for (index in bytes.indices) {
            val changed = bytes.copyOf().also { it[index] = (it[index] + 1).toByte() }
            assertNull(decrypt(Ciphertext(changed), key))
            assertNull(decrypt(Ciphertext(bytes.copyOf(index)), key))
        }
    }

    @Test
    fun `encrypting twice gives different data`() {
        assertNotEquals(encrypt(content, key), encrypt(content, key))
    }

    /** RFC 5869, appendix A.3. */
    @Test
    fun `keys are derived by HKDF`() {
        val secret = SecretBytes(ByteArray(22) { 0x0b })
        val expected = "8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d"
        assertEquals(expected, deriveKey(secret, context = "").toByteArray().toHexString())
    }

    @Test
    fun `each context gives another key`() {
        assertNotEquals(deriveKey(key, "one"), deriveKey(key, "two"))
        assertNotEquals(deriveKey(key, "one"), deriveKey(otherKey, "one"))
    }

    @Test
    fun `random secrets differ`() {
        assertEquals(32, randomSecret().toByteArray().size)
        assertNotEquals(randomSecret(), randomSecret())
    }

    @Test
    fun `secrets are compared by content, cannot be changed from outside and stay out of the text form`() {
        val bytes = byteArrayOf(1, 2)
        val secret = SecretBytes(bytes)
        bytes[0] = 9
        secret.toByteArray()[0] = 9
        assertContentEquals(byteArrayOf(1, 2), secret.toByteArray())
        assertEquals(SecretBytes(byteArrayOf(1, 2)).hashCode(), secret.hashCode())
        assertNotEquals<Any>(secret, "text")
        assertEquals("SecretBytes(hidden)", secret.toString())
    }

    @Test
    fun `encrypted data is compared by content`() {
        val data = Ciphertext(byteArrayOf(1, 2))
        assertEquals(Ciphertext(byteArrayOf(1, 2)), data)
        assertEquals(Ciphertext(byteArrayOf(1, 2)).hashCode(), data.hashCode())
        assertNotEquals<Any>(data, "text")
        assertEquals("Ciphertext(2 bytes)", data.toString())
    }
}
