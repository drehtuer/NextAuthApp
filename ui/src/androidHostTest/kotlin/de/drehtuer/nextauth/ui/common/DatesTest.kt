package de.drehtuer.nextauth.ui.common

import java.util.Locale
import java.util.TimeZone
import kotlin.test.assertEquals
import kotlin.time.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test

class DatesTest {
    private val locale = Locale.getDefault()
    private val zone = TimeZone.getDefault()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.UK)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
    }

    @After
    fun tearDown() {
        Locale.setDefault(locale)
        TimeZone.setDefault(zone)
    }

    @Test
    fun `the last two days have words, by the days of the phone`() {
        // Already the next day in Berlin.
        val now = Instant.parse("2026-10-14T22:30:00Z")
        fun text(time: String) = recentDateText(Instant.parse(time), now)
        assertEquals("today", text("2026-10-14T22:00:00Z"))
        assertEquals("yesterday", text("2026-10-14T21:59:00Z"))
        assertEquals("yesterday", text("2026-10-13T22:00:00Z"))
        assertEquals("13 October 2026", text("2026-10-13T21:59:00Z"))
        assertEquals("15 October 2026", dateText(now))
    }
}
