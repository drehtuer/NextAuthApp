package de.drehtuer.nextauth.ui.google

import de.drehtuer.nextauth.domain.google.CollectedExport
import de.drehtuer.nextauth.domain.google.ExportProblem
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.ui.common.Notice

/** Why an entry cannot be imported. */
internal val OtpAuthProblem.shortText: String
    get() = when (this) {
        OtpAuthProblem.COUNTER_BASED -> "Counter-based codes are not supported"
        OtpAuthProblem.INVALID_KEY -> "Its key is not valid"
        OtpAuthProblem.UNSUPPORTED_ALGORITHM -> "Its algorithm is not supported"
        OtpAuthProblem.UNSUPPORTED_DIGITS -> "Its number of digits is not supported"
        OtpAuthProblem.NOT_OTPAUTH,
        OtpAuthProblem.UNKNOWN_TYPE,
        OtpAuthProblem.UNSUPPORTED_PERIOD,
        OtpAuthProblem.UNSUPPORTED_ENCODER,
        -> "This kind of code is not supported"
    }

/** @param missing how many codes of the export are missing */
internal fun ExportProblem.notice(missing: Int): Notice = when (this) {
    ExportProblem.ALREADY_READ -> Notice(
        "You have already read this code",
        if (missing == 1) "Show the missing one." else "Show one of the missing ones.",
    )
    ExportProblem.OTHER_EXPORT -> Notice("This code belongs to another export", "Finish this one first.")
    ExportProblem.NOT_AN_EXPORT -> Notice(
        "This code is not part of an export",
        "Use the codes that Google Authenticator shows after “Export accounts”.",
    )
}

internal fun codesText(count: Int): String = if (count == 1) "1 code" else "$count codes"

/** Asks whether to go on although codes of [export] are missing. */
internal fun missingNotice(export: CollectedExport): Notice {
    val missing = export.count - export.read
    val whose = if (missing == 1) "one is" else "ones are"
    return Notice(
        if (missing == 1) "One code is missing" else "$missing codes are missing",
        "You have read ${export.read} of ${export.count}. The entries of the missing $whose not imported. " +
            "You can import them later.",
    )
}

/** The provider and the account in one line, or something else if both are empty. */
internal fun nameText(provider: String, account: String): String =
    listOf(provider, account).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { "Without a name" }
