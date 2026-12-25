package de.drehtuer.nextauth.ui.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH

/** The PIN that is being entered with the keys of the app, so that no keyboard app sees it. */
class PinInput {
    private var digits by mutableStateOf("")
    val length: Int get() = digits.length

    /** Whether this can be a PIN. A shorter one would only cost an attempt. */
    val isLongEnough: Boolean get() = length >= MIN_PIN_LENGTH

    fun add(digit: Char) {
        digits += digit
    }

    fun delete() {
        digits = digits.dropLast(1)
    }

    /** Returns the digits and forgets them. */
    fun take(): String = digits.also { digits = "" }
}
