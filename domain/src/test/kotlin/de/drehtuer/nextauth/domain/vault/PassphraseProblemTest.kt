package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PassphraseProblemTest {
    @ParameterizedTest
    @CsvSource("12345678901234567890", "123456789012", "'  spaces    '", "ääääääääääää")
    fun `12 or more characters, entered twice, are accepted`(passphrase: String) {
        assertNull(checkNewPassphrase(passphrase, passphrase))
    }

    @ParameterizedTest
    @CsvSource("''", "12345678901", "ööööööööööö")
    fun `less than 12 characters are too short, also if the repetition differs`(passphrase: String) {
        assertEquals(PassphraseProblem.TOO_SHORT, checkNewPassphrase(passphrase, passphrase))
        assertEquals(PassphraseProblem.TOO_SHORT, checkNewPassphrase(passphrase, "something else"))
    }

    @Test
    fun `a character outside the basic plane counts once`() {
        assertEquals(PassphraseProblem.TOO_SHORT, checkNewPassphrase("😀".repeat(11), "😀".repeat(11)))
        assertNull(checkNewPassphrase("😀".repeat(12), "😀".repeat(12)))
    }

    @ParameterizedTest
    @CsvSource("123456789012, ''", "abcdefghijkl, Abcdefghijkl", "123456789012, '123456789012 '")
    fun `a different repetition is rejected`(passphrase: String, repetition: String) {
        assertEquals(PassphraseProblem.DIFFERENT, checkNewPassphrase(passphrase, repetition))
    }
}
