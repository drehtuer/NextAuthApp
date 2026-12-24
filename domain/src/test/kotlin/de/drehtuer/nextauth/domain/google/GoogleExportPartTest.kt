package de.drehtuer.nextauth.domain.google

import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class GoogleExportPartTest {
    private val key = byteArrayOf(-5, -17, -66, 0, 1)

    private fun read(vararg entries: ExportWriter) =
        assertNotNull(GoogleExportPart.read(exportUri(export(*entries)))).entries

    private fun problem(change: ExportWriter.() -> Unit): OtpAuthProblem? =
        (read(exportedEntry("alice").apply(change)).single() as? ExportedEntry.Unusable)?.problem

    @Test
    fun `reads all entries in their order`() {
        val entries = read(
            exportedEntry("Example:alice", "Example", key).number(4, 1).number(5, 1).number(6, 2),
            exportedEntry("bob", "Other", key).number(4, 2).number(5, 2).number(6, 2),
            exportedEntry("carol", key = key).number(4, 3).number(5, 0).number(6, 0),
        )
        val expected = listOf(
            OtpAccount("Example", "alice", OtpParameters(OtpKey(key))),
            OtpAccount("Other", "bob", OtpParameters(OtpKey(key), OtpAlgorithm.SHA256, digits = 8)),
            OtpAccount("", "carol", OtpParameters(OtpKey(key), OtpAlgorithm.SHA512)),
        )
        assertEquals(expected.map(ExportedEntry::Usable), entries)
    }

    @Test
    fun `settings that are not given have the usual values`() {
        val expected = OtpAccount("", "alice", OtpParameters(OtpKey(key)))
        assertEquals(listOf(ExportedEntry.Usable(expected)), read(exportedEntry("alice", key = key)))
    }

    @Test
    fun `an entry without usable codes keeps its name and has a reason`() {
        val counterBased = exportedEntry("Bank:alice", "Bank").number(6, 1).number(7, 42)
        val expected = ExportedEntry.Unusable("Bank", "alice", OtpAuthProblem.COUNTER_BASED)
        assertEquals(listOf(expected), read(counterBased))

        assertEquals(OtpAuthProblem.UNKNOWN_TYPE, problem { number(6, 9) })
        assertEquals(OtpAuthProblem.UNSUPPORTED_ALGORITHM, problem { number(4, 4) })
        assertEquals(OtpAuthProblem.UNSUPPORTED_DIGITS, problem { number(5, 3) })
        assertEquals(OtpAuthProblem.INVALID_KEY, problem { bytes(1, ByteArray(0)) })
        assertNull(problem { number(6, 2) })
        assertEquals(
            listOf(ExportedEntry.Unusable("", "", OtpAuthProblem.INVALID_KEY)),
            read(ExportWriter()),
        )
    }

    @Test
    fun `reads which part of which export it is`() {
        val part = assertNotNull(GoogleExportPart.read(exportUri(export(index = 2, count = 3, id = -12))))
        assertEquals(listOf(-12, 2, 3), part.run { listOf(export, index, count) })
        // Without these numbers it is the only part.
        val single = assertNotNull(GoogleExportPart.read(exportUri(ExportWriter().number(2, 1).toByteArray())))
        assertEquals(listOf(0, 0, 1), single.run { listOf(export, index, count) })
    }

    @Test
    fun `accepts other ways to write the same text`() {
        val content = export(exportedEntry("alice", key = ByteArray(9) { -5 }))
        val uri = exportUri(content)
        val expected = GoogleExportPart.read(uri)?.entries
        assertEquals(1, expected?.size)
        val variants = listOf(
            " $uri ",
            uri.replace("otpauth-migration", "OTPAUTH-MIGRATION"),
            uri.replace("%2B", "+").replace("%2F", "/").replace("%3D", "="),
            uri.replace("%3D", ""),
            uri.replace("?data=", "?other=1&data=") + "&more=2",
        )
        for (variant in variants) assertEquals(expected, GoogleExportPart.read(variant)?.entries)
    }

    @Test
    fun `ignores fields that it does not know`() {
        val entry = exportedEntry("alice", key = key)
        val extended = exportedEntry("alice", key = key).bytes(8, key).fixed(9, 8).fixed(10, 4).number(11, 5)
        assertEquals(read(entry), read(extended))
    }

    @Test
    fun `rejects what is not a whole export`() {
        val content = export(exportedEntry("alice"))
        val damaged = listOf(
            "https://example.org",
            "otpauth-migration://offline",
            "otpauth-migration://offline?data=",
            "otpauth-migration://offline?data=%",
            "otpauth-migration://offline?data=*",
            // It ends within a number, a length and an entry.
            exportUri(byteArrayOf(8)),
            exportUri(byteArrayOf(10)),
            exportUri(content.copyOf(5)),
            // A number that is too long, an unknown type of field, and a length that is too big or negative.
            exportUri(byteArrayOf(8) + ByteArray(10) { -1 } + 0),
            exportUri(byteArrayOf(11)),
            exportUri(byteArrayOf(10, -1, -1, -1, -1, 15)),
            exportUri(byteArrayOf(10) + ByteArray(9) { -1 } + 1),
            exportUri(byteArrayOf(9, 1)),
            // An entry that is damaged itself, and a field of the wrong type.
            exportUri(ExportWriter().bytes(1, byteArrayOf(8)).toByteArray()),
            exportUri(ExportWriter().number(1, 1).toByteArray()),
            exportUri(ExportWriter().bytes(1, ExportWriter().number(1, 1).toByteArray()).toByteArray()),
            exportUri(ExportWriter().bytes(3, key).toByteArray()),
            // Parts that cannot be.
            exportUri(export(index = 3, count = 3)),
            exportUri(export(index = -1, count = 3)),
            exportUri(export(count = -1)),
        )
        for ((number, text) in damaged.withIndex()) assertNull(GoogleExportPart.read(text), "$number")
    }

    @Test
    fun `the text forms contain no names`() {
        val usable = exportedEntry("alice", "Example")
        val unusable = exportedEntry("alice", "Example").number(6, 1)
        val part = assertNotNull(GoogleExportPart.read(exportUri(export(usable, unusable))))
        for (text in part.entries.map { it.toString() } + part.toString()) {
            assertFalse("alice" in text || "Example" in text, text)
        }
    }
}
