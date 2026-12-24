package de.drehtuer.nextauth.qr

import de.drehtuer.nextauth.domain.qr.GreyPicture
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Test

class ZxingQrCodesTest {
    private val codes = ZxingQrCodes()

    /** A square picture with the QR code of [text] in its middle. */
    private fun picture(text: String, dark: Int = 0, light: Int = 255, degrees: Double = 0.0): GreyPicture {
        val pattern = assertNotNull(codes.create(text))
        val angle = Math.toRadians(degrees)
        val pixels = ByteArray(SIZE * SIZE) { index ->
            val x = index % SIZE - SIZE / 2.0
            val y = index / SIZE - SIZE / 2.0
            val column = ((x * cos(angle) + y * sin(angle)) / SCALE + pattern.size / 2.0).roundToInt()
            val row = ((y * cos(angle) - x * sin(angle)) / SCALE + pattern.size / 2.0).roundToInt()
            val isInside = column in 0..<pattern.size && row in 0..<pattern.size
            (if (isInside && pattern.isDark(column, row)) dark else light).toByte()
        }
        return GreyPicture(SIZE, SIZE, pixels)
    }

    @Test
    fun `reads what it has created`() {
        assertEquals(listOf(URI), codes.read(picture(URI)))
    }

    @Test
    fun `reads a code that is turned`() {
        for (degrees in listOf(20.0, 45.0, 90.0, 180.0, 275.0)) {
            assertEquals(listOf(URI), codes.read(picture(URI, degrees = degrees)), "$degrees")
        }
    }

    @Test
    fun `reads a faint code and a light one on a dark ground`() {
        assertEquals(listOf(URI), codes.read(picture(URI, dark = 110, light = 150)))
        assertEquals(listOf(URI), codes.read(picture(URI, dark = 240, light = 20)))
    }

    @Test
    fun `reads all codes of a picture whose rows have extra bytes`() {
        val left = picture(URI)
        val right = picture("second")
        val stride = 2 * SIZE + 16
        val pixels = ByteArray(stride * SIZE) { index ->
            val x = index % stride
            when {
                x < SIZE -> left.pixels[index / stride * SIZE + x]
                x < 2 * SIZE -> right.pixels[index / stride * SIZE + x - SIZE]
                else -> 0
            }
        }
        assertEquals(setOf(URI, "second"), codes.read(GreyPicture(2 * SIZE, SIZE, pixels, stride)).toSet())
    }

    @Test
    fun `finds nothing in a picture without a code`() {
        assertEquals(emptyList(), codes.read(GreyPicture(SIZE, SIZE, ByteArray(SIZE * SIZE))))
        assertEquals(emptyList(), codes.read(GreyPicture(SIZE, SIZE, Random(1).nextBytes(SIZE * SIZE))))
        assertEquals(emptyList(), codes.read(GreyPicture(1, 1, ByteArray(1))))
    }

    @Test
    fun `a text can be too long for a QR code`() {
        assertNull(codes.create("x".repeat(3000)))
    }

    private companion object {
        const val SIZE = 400
        const val SCALE = 6
        const val URI = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"
    }
}
