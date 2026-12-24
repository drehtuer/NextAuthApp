package de.drehtuer.nextauth.domain.google

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class CollectedExportTest {
    private fun part(index: Long, count: Long = 3, id: Long = 7) = assertNotNull(
        GoogleExportPart.read(
            exportUri(export(exportedEntry("entry $index"), index = index, count = count, id = id)),
        ),
    )

    private fun CollectedExport.with(part: GoogleExportPart) = assertIs<PartResult.Added>(add(part)).export

    private fun CollectedExport.names() = entries.map { (it as ExportedEntry.Usable).account.name }

    @Test
    fun `an export with one code is complete at once`() {
        val export = CollectedExport.of(part(0, count = 1))
        assertTrue(export.isComplete)
        assertEquals(1 to 1, export.read to export.count)
        assertEquals(listOf("entry 0"), export.names())
    }

    @Test
    fun `collects the codes in any order and keeps the order of the entries`() {
        val two = CollectedExport.of(part(2)).with(part(0))
        assertFalse(two.isComplete)
        assertEquals(2 to 3, two.read to two.count)
        assertEquals(listOf("entry 0", "entry 2"), two.names())
        val all = two.with(part(1))
        assertTrue(all.isComplete)
        assertEquals(listOf("entry 0", "entry 1", "entry 2"), all.names())
    }

    @Test
    fun `a code that was already read adds nothing`() {
        assertEquals(PartResult.AlreadyRead, CollectedExport.of(part(1)).add(part(1)))
    }

    @Test
    fun `a code of another export is not mixed in`() {
        val export = CollectedExport.of(part(1))
        assertEquals(PartResult.OtherExport, export.add(part(0, id = 8)))
        assertEquals(PartResult.OtherExport, export.add(part(0, count = 2)))
        assertEquals(PartResult.OtherExport, export.add(part(1, id = 8)))
    }
}
