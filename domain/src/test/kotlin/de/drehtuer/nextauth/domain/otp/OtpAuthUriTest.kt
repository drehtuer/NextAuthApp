package de.drehtuer.nextauth.domain.otp

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class OtpAuthUriTest {
    private val key = OtpKey(checkNotNull(Base32.decode("JBSWY3DPEHPK3PXP")))

    @Test
    fun `a provider's QR code is read, with defaults for what it does not specify`() {
        assertEquals(
            OtpAccount("Example", "alice", OtpParameters(key, OtpAlgorithm.SHA1, digits = 6, period = 30)),
            account("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"),
        )
    }

    @Test
    fun `all parameters are read`() {
        assertEquals(
            OtpParameters(key, OtpAlgorithm.SHA512, digits = 8, period = 60),
            account("otpauth://totp/a?secret=jbswy3dpehpk3pxp&algorithm=SHA512&digits=8&period=60").parameters,
        )
    }

    @ParameterizedTest
    @CsvSource("SHA1, SHA1", "sha256, SHA256", "SHA-512, SHA512", "'', SHA1")
    fun `algorithms are read in their usual spellings`(text: String, algorithm: OtpAlgorithm) {
        assertEquals(algorithm, account("otpauth://totp/a?secret=JBSWY3DP&algorithm=$text").parameters.algorithm)
    }

    @ParameterizedTest
    @CsvSource(
        // The issuer has priority over the prefix of the label, and the prefix is never part of the account.
        "Example:alice?issuer=Example, Example, alice",
        "Example:alice?, Example, alice",
        "Example%3Aalice?, Example, alice",
        "Example:%20alice?, Example, alice",
        "alice?issuer=Example, Example, alice",
        "Old:alice?issuer=New, New, alice",
        "Example:alice?issuer=, Example, alice",
        "alice?, '', alice",
        "Example:?, Example, ''",
        "?issuer=Example, Example, ''",
        "?, '', ''",
        // A colon in the provider or account.
        "A:B:alice?issuer=A:B, A:B, alice",
        "Example:urn:alice?, Example, urn:alice",
        // Special characters.
        "M%C3%BCller%20%26%20Co:j%C3%B6rg%40example.org?, Müller & Co, jörg@example.org",
        "a+b@example.org?issuer=My+Bank, My Bank, a+b@example.org",
        "a/b?issuer=C%2B%2B, C++, a/b",
        "100%?issuer=5%zz, 5%zz, 100%",
        "My Bank:alice?issuer=My Bank, My Bank, alice",
    )
    fun `provider and account are read`(uri: String, provider: String, name: String) {
        val account = account("otpauth://totp/$uri&secret=JBSWY3DP")
        assertEquals(provider to name, account.provider to account.name)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "OTPAUTH://TOTP/a?SECRET=JBSWY3DPEHPK3PXP",
            " otpauth://totp/a?secret=JBSWY3DPEHPK3PXP\n",
            "otpauth://totp?secret=JBSWY3DPEHPK3PXP",
            "otpauth://totp/a?secret=JBSWY3DPEHPK3PXP#fragment",
            "otpauth://totp/a?secret=JBSW%20Y3DP+EHPK3PXP%3D%3D",
            "otpauth://totp/a?&&unknown&secret=JBSWY3DPEHPK3PXP&secret=MY&image=https://example.org/a.png?b=c",
        ],
    )
    fun `unusual but valid forms are accepted`(uri: String) {
        assertEquals(OtpParameters(key), account(uri).parameters)
    }

    @ParameterizedTest
    @CsvSource(
        "https://example.org/totp/a?secret=JBSWY3DP, NOT_OTPAUTH",
        "otpauth-migration://offline?data=AAAA, NOT_OTPAUTH",
        "JBSWY3DP, NOT_OTPAUTH",
        "'', NOT_OTPAUTH",
        "otpauth://hotp/a?secret=JBSWY3DP&counter=1, COUNTER_BASED",
        "otpauth://HOTP/a, COUNTER_BASED",
        "otpauth://motp/a?secret=JBSWY3DP, UNKNOWN_TYPE",
        "otpauth://?secret=JBSWY3DP, UNKNOWN_TYPE",
        "otpauth://totp/a, INVALID_KEY",
        "otpauth://totp/a?secret=, INVALID_KEY",
        "otpauth://totp/a?secret=JBSW1, INVALID_KEY",
        "otpauth://totp/a?secret=JBSWY3DP&algorithm=MD5, UNSUPPORTED_ALGORITHM",
        "otpauth://totp/a?secret=JBSWY3DP&digits=5, UNSUPPORTED_DIGITS",
        "otpauth://totp/a?secret=JBSWY3DP&digits=9, UNSUPPORTED_DIGITS",
        "otpauth://totp/a?secret=JBSWY3DP&digits=six, UNSUPPORTED_DIGITS",
        "otpauth://totp/a?secret=JBSWY3DP&period=0, UNSUPPORTED_PERIOD",
        "otpauth://totp/a?secret=JBSWY3DP&period=301, UNSUPPORTED_PERIOD",
        "otpauth://totp/a?secret=JBSWY3DP&period=99999999999, UNSUPPORTED_PERIOD",
        // KeePassXC marks Steam's codes like this. They consist of letters.
        "otpauth://totp/a?secret=JBSWY3DP&encoder=steam, UNSUPPORTED_ENCODER",
    )
    fun `what gives no supported codes is rejected with the reason`(uri: String, problem: OtpAuthProblem) {
        assertEquals(OtpAuthResult.Rejected(problem), OtpAuthUri.read(uri))
    }

    @Test
    fun `all values are written explicitly`() {
        assertEquals(
            "otpauth://totp/My%20Bank:a%2Bb%40example.org" +
                "?secret=JBSWY3DPEHPK3PXP&issuer=My%20Bank&algorithm=SHA1&digits=6&period=30",
            OtpAuthUri.write(OtpAccount("My Bank", "a+b@example.org", OtpParameters(key))),
        )
        assertEquals(
            "otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&algorithm=SHA256&digits=8&period=60",
            OtpAuthUri.write(OtpAccount("", "alice", OtpParameters(key, OtpAlgorithm.SHA256, digits = 8, period = 60))),
        )
    }

    @Test
    fun `reading returns what was written`() {
        val texts = listOf("", "a", "a:b", ":", "a b", "ä&=?#/%+€😀", "100%", "%41", "~-._", "\"<>\\")
        for (provider in texts) {
            for (name in texts) {
                for (algorithm in OtpAlgorithm.entries) {
                    val account = OtpAccount(provider, name, OtpParameters(key, algorithm, digits = 7, period = 45))
                    assertEquals(
                        OtpAuthResult.Read(account),
                        OtpAuthUri.read(OtpAuthUri.write(account)),
                        "$provider|$name",
                    )
                }
            }
        }
    }

    @Test
    fun `the text forms contain no provider, account or key`() {
        val result = OtpAuthUri.read("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP")
        for (hidden in listOf("Example", "alice", "JBSWY3DPEHPK3PXP")) assertFalse(hidden in result.toString())
    }

    private fun account(uri: String) = assertIs<OtpAuthResult.Read>(OtpAuthUri.read(uri)).account
}
