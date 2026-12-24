package de.drehtuer.nextauth.domain.qr

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class FoundCodeTest {
    private val code = FoundCode("a secret text", listOf(PicturePoint(1f, 2f), PicturePoint(3f, 4f)))

    @Test
    fun `moves all corners and keeps the text`() {
        val expected = FoundCode("a secret text", listOf(PicturePoint(2f, 2f), PicturePoint(6f, 4f)))
        assertEquals(expected, code.moved { it.copy(x = it.x * 2) })
    }

    @Test
    fun `the text form does not contain the text`() {
        assertEquals("FoundCode(corners=[PicturePoint(x=1.0, y=2.0), PicturePoint(x=3.0, y=4.0)])", code.toString())
    }
}
