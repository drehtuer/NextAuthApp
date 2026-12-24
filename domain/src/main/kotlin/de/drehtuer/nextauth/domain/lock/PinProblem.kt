package de.drehtuer.nextauth.domain.lock

/** Why a new PIN is not accepted. */
enum class PinProblem { TOO_SHORT, NOT_ONLY_DIGITS, DIFFERENT }

const val MIN_PIN_LENGTH = 6

/** The problem of a new [pin] that was entered twice, or null if it can be used. */
fun checkNewPin(pin: String, repetition: String): PinProblem? = when {
    !pin.all { it in '0'..'9' } -> PinProblem.NOT_ONLY_DIGITS
    pin.length < MIN_PIN_LENGTH -> PinProblem.TOO_SHORT
    pin != repetition -> PinProblem.DIFFERENT
    else -> null
}
