package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Asks for the fingerprint, PIN or passphrase before a single action in the unlocked app.
 *
 * @param onAccepted does what the user has asked for
 */
class UnlockAgainModel(
    private val check: UnlockAgain,
    private val scope: CoroutineScope,
    private val onAccepted: () -> Unit,
) {
    val pin = TextFieldState()
    val passphrase = TextFieldState()
    var quickUnlock by mutableStateOf(check.quickUnlock)
        private set
    var prefersPassphrase by mutableStateOf(false)
        private set

    /** Why the last input was not accepted, or null. */
    var problem by mutableStateOf<String?>(null)
        private set
    private var isChecking = false

    /** What the user has to enter. [QuickUnlockMethod.NONE] is the passphrase. */
    val method: QuickUnlockMethod
        get() = if (quickUnlock.isUsable && !prefersPassphrase) quickUnlock.method else QuickUnlockMethod.NONE

    fun askForFingerprint() {
        if (method == QuickUnlockMethod.FINGERPRINT) check { check.check(QuickUnlockInput.Fingerprint) }
    }

    fun confirmPin() {
        val input = QuickUnlockInput.Pin(pin.text.toString())
        pin.clearText()
        check { check.check(input) }
    }

    fun confirmPassphrase() = check {
        val isRight = check.check(passphrase.text.toString())
        if (!isRight) problem = "Wrong passphrase"
        AccessResult.PassphraseNeeded.takeUnless { isRight }
    }

    fun usePassphrase() {
        prefersPassphrase = true
        problem = null
    }

    private fun check(input: suspend () -> AccessResult?) {
        if (isChecking) return
        isChecking = true
        problem = null
        scope.launch {
            val rejection = input()
            isChecking = false
            quickUnlock = check.quickUnlock
            if (rejection == null) onAccepted() else problem = rejection.text ?: problem
        }
    }
}
