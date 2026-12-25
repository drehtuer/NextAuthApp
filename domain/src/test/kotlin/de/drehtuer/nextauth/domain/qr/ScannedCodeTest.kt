package de.drehtuer.nextauth.domain.qr

import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class ScannedCodeTest {
    private val website = "https://example.org"
    private val counter = "otpauth://hotp/Example:alice?secret=JBSWY3DPEHPK3PXP&counter=1"
    private val entry = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"

    @Test
    fun `an otpauth code is an entry, which the text form hides`() {
        val scanned = assertIs<ScannedCode.Entry>(ScannedCode.of(listOf(entry)))
        assertEquals("Example" to "alice", scanned.entry.account.run { provider to name })
        assertFalse("alice" in scanned.toString())
    }

    @Test
    fun `names why a code cannot be used`() {
        assertEquals(ScannedCode.Unusable(OtpAuthProblem.NOT_OTPAUTH), ScannedCode.of(listOf(website)))
        assertEquals(ScannedCode.Unusable(OtpAuthProblem.COUNTER_BASED), ScannedCode.of(listOf(counter)))
    }

    @Test
    fun `recognises an export of Google Authenticator`() {
        val codes = listOf(" OTPAUTH-MIGRATION://offline?data=abc", "otpauth-migration://offline?data=def")
        val export = assertIs<ScannedCode.GoogleExport>(ScannedCode.of(codes + website))
        assertEquals(codes, export.texts)
        assertFalse("abc" in export.toString())
    }

    @Test
    fun `of several codes, the usable one counts, then the one with the better reason`() {
        assertIs<ScannedCode.Entry>(ScannedCode.of(listOf(website, counter, entry)))
        assertEquals(ScannedCode.Unusable(OtpAuthProblem.COUNTER_BASED), ScannedCode.of(listOf(website, counter)))
        assertNull(ScannedCode.of(emptyList()))
    }
}
