package de.drehtuer.nextauth.ui.scan

import de.drehtuer.nextauth.domain.otp.OtpAuthProblem

internal val ScanProblem.text: String
    get() = when (this) {
        is ScanProblem.Unusable -> problem.text
        ScanProblem.GoogleExport -> "This is an export of Google Authenticator. The app cannot import it yet"
        ScanProblem.NothingInImage -> "There is no QR code in this image"
        ScanProblem.UnreadableImage -> "This image cannot be read"
    }

internal val OtpAuthProblem.text: String
    get() = when (this) {
        OtpAuthProblem.NOT_OTPAUTH -> "This is not an authenticator code"
        OtpAuthProblem.COUNTER_BASED -> "Counter-based codes are not supported"
        OtpAuthProblem.INVALID_KEY -> "The key in this code is not valid"
        OtpAuthProblem.UNKNOWN_TYPE,
        OtpAuthProblem.UNSUPPORTED_ALGORITHM,
        OtpAuthProblem.UNSUPPORTED_DIGITS,
        OtpAuthProblem.UNSUPPORTED_PERIOD,
        OtpAuthProblem.UNSUPPORTED_ENCODER,
        -> "The app does not support this kind of code"
    }
