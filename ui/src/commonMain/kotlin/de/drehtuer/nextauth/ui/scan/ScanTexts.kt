package de.drehtuer.nextauth.ui.scan

import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.ui.common.Notice

/** Why nothing was added, and what to do about it. */
internal val ScanProblem.notice: Notice
    get() = when (this) {
        is ScanProblem.Unusable -> problem.notice.let {
            if (isWebAddress) it.copy(text = "It contains a web address. ${it.text}") else it
        }
        ScanProblem.GoogleExport -> Notice(
            "This is an export of Google Authenticator",
            "NextAuth cannot import it yet. Scan the code of a single account.",
        )
        ScanProblem.NothingInImage ->
            Notice("There is no QR code in this image", "Choose an image that shows the whole code.")
        ScanProblem.UnreadableImage -> Notice("This image cannot be read", "Choose another one.")
    }

private val OtpAuthProblem.notice: Notice
    get() = when (this) {
        OtpAuthProblem.NOT_OTPAUTH -> Notice(
            "This is not an authenticator code",
            "Look for the code that the website shows for two-factor login.",
        )
        OtpAuthProblem.COUNTER_BASED -> Notice(
            "Counter-based codes are not supported",
            "Nothing was added. Ask the website for a time-based code, often called TOTP.",
        )
        OtpAuthProblem.INVALID_KEY ->
            Notice("The key in this code is not valid", "Reload the website and try its new code.")
        OtpAuthProblem.UNKNOWN_TYPE,
        OtpAuthProblem.UNSUPPORTED_ALGORITHM,
        OtpAuthProblem.UNSUPPORTED_DIGITS,
        OtpAuthProblem.UNSUPPORTED_PERIOD,
        OtpAuthProblem.UNSUPPORTED_ENCODER,
        -> Notice(
            "This kind of code is not supported",
            "Nothing was added. Ask the website for the usual time-based code with 6 digits.",
        )
    }
