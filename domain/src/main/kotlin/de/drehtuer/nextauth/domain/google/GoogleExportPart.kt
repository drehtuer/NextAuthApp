package de.drehtuer.nextauth.domain.google

import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import java.net.URLDecoder
import java.util.Base64

/** An entry of an export. The text forms leave out the names. */
sealed interface ExportedEntry {
    data class Usable(val account: OtpAccount) : ExportedEntry

    /** The app cannot generate codes for it because of the [problem]. */
    data class Unusable(val provider: String, val name: String, val problem: OtpAuthProblem) : ExportedEntry {
        override fun toString(): String = "Unusable($problem)"
    }
}

/**
 * The content of one QR code of an export of Google Authenticator. Google does not document the format; others have
 * worked it out, for example for Aegis.
 *
 * @property export the number that all codes of one export have in common
 * @property index the place of this code in the export, from 0
 * @property count the number of codes of the export
 */
class GoogleExportPart private constructor(
    val export: Int,
    val index: Int,
    val count: Int,
    val entries: List<ExportedEntry>,
) {
    override fun toString(): String = "GoogleExportPart(${index + 1} of $count)"

    companion object {
        internal const val SCHEME = "otpauth-migration://"
        private const val DATA = "data="
        private const val ENTRY = 1
        private const val COUNT = 3
        private const val INDEX = 4
        private const val EXPORT = 5

        /** Google Authenticator puts ten entries into one code, so a higher number comes from somewhere else. */
        private const val MAX_COUNT = 100

        /** Reads the text of a QR code. Null if it is not an export or is damaged. */
        fun read(uri: String): GoogleExportPart? {
            val text = uri.trim()
            if (!text.startsWith(SCHEME, ignoreCase = true)) return null
            val data = text.substringAfter('?', "").split('&').find { it.startsWith(DATA) } ?: return null
            return try {
                // A plus sign that is not escaped is read as a space.
                val base64 = URLDecoder.decode(data.drop(DATA.length), Charsets.UTF_8).replace(' ', '+')
                read(Base64.getDecoder().decode(base64))
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: DamagedExportException) {
                null
            }
        }

        private fun read(content: ByteArray): GoogleExportPart? {
            if (content.isEmpty()) return null
            val fields = ProtoReader(content).fields()
            fun number(field: Int) = fields.lastOrNull { it.first == field }?.second?.toInt() ?: 0
            val entries = fields.filter { it.first == ENTRY }.map { readExportedEntry(it.second.toBytes()) }
            val count = number(COUNT).let { if (it == 0) 1 else it }
            val index = number(INDEX)
            if (count > MAX_COUNT || index !in 0..<count) return null
            return GoogleExportPart(number(EXPORT), index, count, entries)
        }
    }
}
