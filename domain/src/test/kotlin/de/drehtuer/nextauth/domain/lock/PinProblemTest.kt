package de.drehtuer.nextauth.domain.lock

import kotlin.test.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PinProblemTest {
    @ParameterizedTest
    @CsvSource(
        "123456, 123456,",
        "0123456789, 0123456789,",
        "12345, 12345, TOO_SHORT",
        "'', '', TOO_SHORT",
        "12345, 123456, TOO_SHORT",
        "123456, 123457, DIFFERENT",
        "123456, '', DIFFERENT",
        "12345a, 12345a, NOT_ONLY_DIGITS",
        "12 3456, 12 3456, NOT_ONLY_DIGITS",
        "١٢٣٤٥٦, ١٢٣٤٥٦, NOT_ONLY_DIGITS",
    )
    fun `a PIN has at least 6 digits and is entered twice`(pin: String, repetition: String, problem: PinProblem?) {
        assertEquals(problem, checkNewPin(pin, repetition))
    }
}
