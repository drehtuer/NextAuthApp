package de.drehtuer.nextauth.domain.google

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

/** Reading the QR codes of an export, by the scenarios of the `entry-import` spec. */
class ExportReadingTest {
    private val website = "https://example.org"

    private fun code(index: Long, count: Long = 3, id: Long = 7) =
        exportUri(export(exportedEntry("entry $index"), index = index, count = count, id = id))

    private fun ExportReading.progress() = export?.run { read to count }

    @Test
    fun `begins with any code and collects the others`() {
        val nothing = ExportReading()
        assertNull(nothing.export)
        val two = nothing.with(listOf(code(2))).with(listOf(code(0)))
        assertEquals(2 to 3, two.progress())
        assertNull(two.problem)
        assertFalse(two.isComplete)
        assertTrue(two.with(listOf(code(1))).isComplete)
        assertFalse(nothing.isComplete)
    }

    @Test
    fun `reads several codes at once`() {
        val all = ExportReading().with(listOf(code(2), code(0), code(1)))
        assertTrue(all.isComplete)
        assertNull(all.problem)
    }

    @Test
    fun `says why nothing was added, and keeps what was read`() {
        val one = ExportReading().with(listOf(code(0)))
        fun problem(vararg texts: String) =
            one.with(texts.toList()).also { assertEquals(1 to 3, it.progress()) }.problem
        assertEquals(ExportProblem.ALREADY_READ, problem(code(0)))
        assertEquals(ExportProblem.OTHER_EXPORT, problem(code(1, id = 8)))
        assertEquals(ExportProblem.NOT_AN_EXPORT, problem(website))
        assertEquals(ExportProblem.NOT_AN_EXPORT, problem("otpauth-migration://offline?data=!"))
        // The one that the user can do something about.
        assertEquals(ExportProblem.OTHER_EXPORT, problem(website, code(0), code(1, id = 8)))
        assertEquals(ExportProblem.ALREADY_READ, problem(website, code(0)))
        assertNull(one.with(listOf(website)).with(listOf(code(1))).problem)
    }

    @Test
    fun `other codes next to a new one do not matter, but those of another export do`() {
        val one = ExportReading().with(listOf(website, code(0), code(0)))
        assertEquals(1 to 3, one.progress())
        assertNull(one.problem)
        assertEquals(ExportProblem.OTHER_EXPORT, one.with(listOf(code(1), code(2, id = 8))).problem)
    }

    @Test
    fun `an export with impossibly many codes is damaged`() {
        assertNull(GoogleExportPart.read(code(0, count = 101)))
        assertNotNull(GoogleExportPart.read(code(0, count = 100)))
    }
}
