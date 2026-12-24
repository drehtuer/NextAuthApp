package de.drehtuer.nextauth.domain.otp

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class CodeTextTest {
    @Test
    fun `codes of every length are split in the middle`() {
        assertEquals("123 456", groupedForReading("123456"))
        assertEquals("123 4567", groupedForReading("1234567"))
        assertEquals("1234 5678", groupedForReading("12345678"))
    }
}
