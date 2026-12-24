package de.drehtuer.nextauth.domain.qr

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class QrCodesTest {
    @Test
    fun `a pattern has columns and rows, and hides them in its text form`() {
        val pattern = QrPattern(2, booleanArrayOf(false, true, false, false))
        assertTrue(pattern.isDark(column = 1, row = 0))
        assertFalse(pattern.isDark(column = 0, row = 1))
        assertEquals("QrPattern(2)", pattern.toString())
        assertFailsWith<IllegalArgumentException> { QrPattern(2, BooleanArray(3)) }
    }

    @Test
    fun `the last row of a picture can be shorter than the distance between the rows`() {
        assertEquals(4, GreyPicture(width = 3, height = 2, ByteArray(7), rowStride = 4).rowStride)
    }

    @Test
    fun `a picture needs enough pixels for its size`() {
        assertFailsWith<IllegalArgumentException> { GreyPicture(3, 2, ByteArray(5)) }
        assertFailsWith<IllegalArgumentException> { GreyPicture(0, 2, ByteArray(5)) }
        assertFailsWith<IllegalArgumentException> { GreyPicture(3, 0, ByteArray(5)) }
        assertFailsWith<IllegalArgumentException> { GreyPicture(3, 1, ByteArray(5), rowStride = 2) }
    }
}
