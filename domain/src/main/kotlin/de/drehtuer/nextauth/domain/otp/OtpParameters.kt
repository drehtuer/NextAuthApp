package de.drehtuer.nextauth.domain.otp

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Instant

/** The hash function of a code. [macName] is its name in Java's cryptography. */
enum class OtpAlgorithm(internal val macName: String) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512"),
}

/** Everything that determines the codes of an entry. The [period] is in seconds. */
data class OtpParameters(
    val key: OtpKey,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = DEFAULT_DIGITS,
    val period: Int = DEFAULT_PERIOD,
) {
    init {
        require(digits in SUPPORTED_DIGITS) { "Unsupported number of digits: $digits" }
        require(period in SUPPORTED_PERIODS) { "Unsupported period: $period" }
    }

    /** The code that is valid at the time [now], by RFC 6238. */
    fun codeAt(now: Instant): String = codeFor(Math.floorDiv(now.epochSeconds, period.toLong()))

    /** The code with the number [counter], by RFC 4226. */
    internal fun codeFor(counter: Long): String {
        val mac = Mac.getInstance(algorithm.macName)
        mac.init(SecretKeySpec(key.toByteArray(), algorithm.macName))
        val hash = mac.doFinal(ByteBuffer.allocate(Long.SIZE_BYTES).putLong(counter).array())
        // The last four bits say where in the hash the 31-bit number starts, whose last digits are the code.
        val offset = hash.last().toInt() and LOW_FOUR_BITS
        val number = ByteBuffer.wrap(hash).getInt(offset) and Int.MAX_VALUE
        return number.toString().padStart(digits, '0').takeLast(digits)
    }

    companion object {
        const val DEFAULT_DIGITS = 6
        const val DEFAULT_PERIOD = 30
        val SUPPORTED_DIGITS = 6..8
        val SUPPORTED_PERIODS = 1..300

        private const val LOW_FOUR_BITS = 0xf
    }
}
