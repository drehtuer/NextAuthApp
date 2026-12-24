package de.drehtuer.nextauth.domain.otp

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class CodeGenerationTest {
    /** RFC 4226, appendix D. */
    @ParameterizedTest
    @CsvSource(
        "0, 755224",
        "1, 287082",
        "2, 359152",
        "3, 969429",
        "4, 338314",
        "5, 254676",
        "6, 287922",
        "7, 162583",
        "8, 399871",
        "9, 520489",
    )
    fun `the codes match the test vectors of RFC 4226`(counter: Long, code: String) {
        assertEquals(code, OtpParameters(testKey(20)).codeFor(counter))
    }

    /** RFC 6238, appendix B with erratum 2866: each algorithm has a key of the length of its hash. */
    @ParameterizedTest
    @CsvSource(
        "59, 94287082, 46119246, 90693936",
        "1111111109, 07081804, 68084774, 25091201",
        "1111111111, 14050471, 67062674, 99943326",
        "1234567890, 89005924, 91819424, 93441116",
        "2000000000, 69279037, 90698825, 38618901",
        "20000000000, 65353130, 77737706, 47863826",
    )
    fun `the codes match the test vectors of RFC 6238`(time: Long, sha1: String, sha256: String, sha512: String) {
        fun code(algorithm: OtpAlgorithm, keyLength: Int) =
            OtpParameters(testKey(keyLength), algorithm, digits = 8).codeAt(Instant.fromEpochSeconds(time))

        assertEquals(sha1, code(OtpAlgorithm.SHA1, 20))
        assertEquals(sha256, code(OtpAlgorithm.SHA256, 32))
        assertEquals(sha512, code(OtpAlgorithm.SHA512, 64))
    }

    @Test
    fun `an entry with a key only uses SHA-1, 6 digits and 30 seconds`() {
        assertEquals(OtpParameters(testKey(20), OtpAlgorithm.SHA1, digits = 6, period = 30), OtpParameters(testKey(20)))
    }

    @ParameterizedTest
    @CsvSource("6, 081804", "7, 7081804", "8, 07081804")
    fun `a code has the digits of the entry, with leading zeros`(digits: Int, code: String) {
        assertEquals(code, OtpParameters(testKey(20), digits = digits).codeAt(Instant.fromEpochSeconds(1111111109)))
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 30, 60, 300])
    fun `the code changes with the period of the entry`(period: Int) {
        val parameters = OtpParameters(testKey(20), period = period)
        assertEquals(parameters.codeFor(0), parameters.codeAt(Instant.fromEpochSeconds(period.toLong(), -1)))
        assertEquals(parameters.codeFor(1), parameters.codeAt(Instant.fromEpochSeconds(period.toLong())))
    }

    @Test
    fun `a clock before 1970 does not fail`() {
        val parameters = OtpParameters(testKey(20))
        assertEquals(parameters.codeFor(-1), parameters.codeAt(Instant.fromEpochSeconds(-1)))
    }

    @ParameterizedTest
    @ValueSource(ints = [5, 9])
    fun `other numbers of digits are rejected`(digits: Int) {
        assertFailsWith<IllegalArgumentException> { OtpParameters(testKey(20), digits = digits) }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 301])
    fun `periods outside of 1 to 300 seconds are rejected`(period: Int) {
        assertFailsWith<IllegalArgumentException> { OtpParameters(testKey(20), period = period) }
    }

    /** The key of the RFCs: the digits 1 to 9 and 0, repeated. */
    private fun testKey(length: Int) = OtpKey(ByteArray(length) { ('0' + (it + 1) % 10).code.toByte() })
}
