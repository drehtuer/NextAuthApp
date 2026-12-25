package de.drehtuer.nextauth.domain.qr

import de.drehtuer.nextauth.domain.google.GoogleExportPart
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.otp.OtpAuthResult
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.vault.NewEntry

/** What the text of a QR code means for the app. */
sealed interface ScannedCode {
    data class Entry(val entry: NewEntry) : ScannedCode

    /** Codes that Google Authenticator exports its entries with. The text form leaves out the [texts]. */
    data class GoogleExport(val texts: List<String>) : ScannedCode {
        override fun toString(): String = "GoogleExport(${texts.size})"
    }

    data class Unusable(val problem: OtpAuthProblem) : ScannedCode

    companion object {
        /**
         * The meaning of the QR codes of one picture, or null if there are none. The first one that can be used counts,
         * because a website can show others next to it. Of an export, all codes are used.
         */
        fun of(texts: List<String>): ScannedCode? {
            val codes = texts.map(::of)
            val usable = codes.firstOrNull { it !is Unusable }
            if (usable is GoogleExport) return GoogleExport(codes.filterIsInstance<GoogleExport>().flatMap { it.texts })
            return usable
                ?: codes.firstOrNull { it != Unusable(OtpAuthProblem.NOT_OTPAUTH) }
                ?: codes.firstOrNull()
        }

        private fun of(text: String): ScannedCode {
            if (text.trim().startsWith(GoogleExportPart.SCHEME, ignoreCase = true)) return GoogleExport(listOf(text))
            return when (val result = OtpAuthUri.read(text)) {
                is OtpAuthResult.Read -> Entry(NewEntry(result.account))
                is OtpAuthResult.Rejected -> Unusable(result.problem)
            }
        }
    }
}
