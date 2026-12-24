package de.drehtuer.nextauth.domain.qr

import de.drehtuer.nextauth.domain.google.GoogleExportPart
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.otp.OtpAuthResult
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.vault.NewEntry

/** What the text of a QR code means for the app. */
sealed interface ScannedCode {
    data class Entry(val entry: NewEntry) : ScannedCode

    /** One of the codes that Google Authenticator exports its entries with. */
    data object GoogleExport : ScannedCode

    data class Unusable(val problem: OtpAuthProblem) : ScannedCode

    companion object {
        /**
         * The meaning of the QR codes of one picture, or null if there are none. The first one that can be used counts,
         * because a website can show others next to it.
         */
        fun of(texts: List<String>): ScannedCode? {
            val codes = texts.map(::of)
            return codes.firstOrNull { it !is Unusable }
                ?: codes.firstOrNull { it != Unusable(OtpAuthProblem.NOT_OTPAUTH) }
                ?: codes.firstOrNull()
        }

        private fun of(text: String): ScannedCode {
            if (text.trim().startsWith(GoogleExportPart.SCHEME, ignoreCase = true)) return GoogleExport
            return when (val result = OtpAuthUri.read(text)) {
                is OtpAuthResult.Read -> Entry(NewEntry(result.account))
                is OtpAuthResult.Rejected -> Unusable(result.problem)
            }
        }
    }
}
