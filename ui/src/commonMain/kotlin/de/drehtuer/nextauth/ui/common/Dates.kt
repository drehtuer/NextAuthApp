package de.drehtuer.nextauth.ui.common

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** The day in the language and time zone of the phone. */
internal fun dateText(time: Instant): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).format(time.toLocalDate())

/** Like [dateText], but with words for the last two days. */
internal fun recentDateText(time: Instant, now: Instant): String = when (time.toLocalDate()) {
    now.toLocalDate() -> "today"
    now.toLocalDate().minusDays(1) -> "yesterday"
    else -> dateText(time)
}

/** The day so that names of files are in the order of time. */
internal fun fileDateText(time: Instant): String = time.toLocalDate().toString()

private fun Instant.toLocalDate(): LocalDate = toJavaInstant().atZone(ZoneId.systemDefault()).toLocalDate()
