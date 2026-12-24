package de.drehtuer.nextauth.domain.google

import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters

private const val KEY = 1
private const val NAME = 2
private const val ISSUER = 3
private const val ALGORITHM = 4
private const val DIGITS = 5
private const val TYPE = 6

private const val COUNTER_BASED = 1

// 0 means that the value is not given.
private val TIME_BASED = setOf(0, 2)
private val ALGORITHMS =
    mapOf(0 to OtpAlgorithm.SHA1, 1 to OtpAlgorithm.SHA1, 2 to OtpAlgorithm.SHA256, 3 to OtpAlgorithm.SHA512)
private val DIGIT_COUNTS = mapOf(0 to 6, 1 to 6, 2 to 8)

/** Reads one entry of an export. All have a period of 30 seconds, because Google Authenticator knows no other. */
internal fun readExportedEntry(content: ByteArray): ExportedEntry {
    // If a field appears several times, the last one counts.
    val fields = ProtoReader(content).fields().toMap()
    fun text(field: Int) = fields[field]?.toBytes()?.decodeToString().orEmpty()
    fun number(field: Int) = fields[field]?.toInt() ?: 0

    val (provider, name) = OtpAuthUri.readLabel(text(NAME), text(ISSUER)).run { first.trim() to second.trim() }
    val key = fields[KEY]?.toBytes() ?: ByteArray(0)
    val algorithm = ALGORITHMS[number(ALGORITHM)]
    val digits = DIGIT_COUNTS[number(DIGITS)]
    val type = number(TYPE)
    fun unusable(problem: OtpAuthProblem) = ExportedEntry.Unusable(provider, name, problem)
    return when {
        type == COUNTER_BASED -> unusable(OtpAuthProblem.COUNTER_BASED)
        type !in TIME_BASED -> unusable(OtpAuthProblem.UNKNOWN_TYPE)
        key.isEmpty() -> unusable(OtpAuthProblem.INVALID_KEY)
        algorithm == null -> unusable(OtpAuthProblem.UNSUPPORTED_ALGORITHM)
        digits == null -> unusable(OtpAuthProblem.UNSUPPORTED_DIGITS)
        else -> ExportedEntry.Usable(OtpAccount(provider, name, OtpParameters(OtpKey(key), algorithm, digits)))
    }
}
