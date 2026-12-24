package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.Base32
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class EntryInputTest {
    private val key = OtpKey(checkNotNull(Base32.decode("JBSWY3DPEHPK3PXP")))
    private val input = EntryInput("GitHub", "alice", "jbsw y3dp ehpk 3pxp")

    @Test
    fun `a key can have spaces and lower case, and the rest has default values`() {
        assertEquals(emptySet(), input.problems)
        assertEquals(NewEntry(OtpAccount("GitHub", "alice", OtpParameters(key))), input.read())
    }

    @Test
    fun `takes over everything that was entered`() {
        val read = input.copy(
            provider = " GitHub ",
            account = " alice ",
            link = " https://github.com/login ",
            algorithm = OtpAlgorithm.SHA512,
            digits = 8,
            period = " 60 ",
        ).read()
        val parameters = OtpParameters(key, OtpAlgorithm.SHA512, digits = 8, period = 60)
        assertEquals(NewEntry(OtpAccount("GitHub", "alice", parameters), "https://github.com/login"), read)
    }

    @Test
    fun `an empty or invalid key is a problem`() {
        for (key in listOf("", "  ", "not base32!", "J")) {
            assertEquals(setOf(EntryProblem.INVALID_KEY), input.copy(key = key).problems)
            assertNull(input.copy(key = key).read())
        }
    }

    @Test
    fun `needs a provider or an account`() {
        assertEquals(setOf(EntryProblem.NO_NAME), input.copy(provider = " ", account = "").problems)
        assertEquals(emptySet(), input.copy(provider = "").problems)
        assertEquals(emptySet(), input.copy(account = "").problems)
    }

    @Test
    fun `the period is a number from 1 to 300`() {
        for (period in listOf("", "0", "301", "-1", "half a minute", "30.5")) {
            assertEquals(setOf(EntryProblem.INVALID_PERIOD), input.copy(period = period).problems, period)
        }
        for (period in listOf("1", "300")) assertEquals(emptySet(), input.copy(period = period).problems)
    }

    @Test
    fun `all problems are named together`() {
        val problems = EntryInput("", "", "", "javascript:alert(1)", period = "").problems
        assertEquals(EntryProblem.entries.toSet(), problems)
    }

    @Test
    fun `only web addresses are links`() {
        for (link in listOf("https://example.org", "HTTP://example.org/a?b=c#d", "http://[::1]:80/")) {
            assertTrue(isWebAddress(link), link)
        }
        val others = listOf(
            "javascript:alert(1)",
            "example.org",
            "https://",
            "https:///path",
            "https://a b",
            "file:///sdcard/a",
            "intent://a#Intent;end",
            "x https://a",
        )
        for (link in others) assertFalse(isWebAddress(link), link)
        assertEquals(setOf(EntryProblem.INVALID_LINK), input.copy(link = "example.org").problems)
    }

    @Test
    fun `the text forms contain nothing of the entry`() {
        assertEquals("EntryInput(hidden)", input.toString())
        assertEquals("NewEntry(hidden)", input.read().toString())
    }
}
