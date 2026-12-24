package de.drehtuer.nextauth.domain.otp

import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import org.junit.jupiter.api.Test

class OtpKeyTest {
    private val key = OtpKey(byteArrayOf(1, 2, 3))

    @Test
    fun `keys with the same bytes are equal`() {
        val same = OtpKey(byteArrayOf(1, 2, 3))
        assertEquals(key, same)
        assertEquals(key.hashCode(), same.hashCode())
        assertNotEquals(key, OtpKey(byteArrayOf(1, 2, 4)))
        assertNotEquals<Any>(key, "a text")
    }

    @Test
    fun `a key does not change with the arrays it was created from or returned`() {
        val bytes = byteArrayOf(1, 2, 3)
        val key = OtpKey(bytes)
        bytes[0] = 9
        key.toByteArray()[1] = 9
        assertContentEquals(byteArrayOf(1, 2, 3), key.toByteArray())
    }

    @Test
    fun `an empty key is rejected`() {
        assertFailsWith<IllegalArgumentException> { OtpKey(byteArrayOf()) }
    }

    @Test
    fun `the text form contains no part of the key`() {
        assertEquals("OtpKey(hidden)", key.toString())
        assertEquals(
            "OtpParameters(key=OtpKey(hidden), algorithm=SHA1, digits=6, period=30)",
            OtpParameters(key).toString(),
        )
    }
}
