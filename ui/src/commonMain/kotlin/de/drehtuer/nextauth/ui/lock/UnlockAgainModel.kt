package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.ui.common.TypedProblem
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
    val pin = PinInput()
    val passphrase = TextFieldState()
    var quickUnlock by mutableStateOf(check.quickUnlock)
        private set
    var prefersPassphrase by mutableStateOf(false)
        private set

    /** Set if the passphrase was wrong. */
    val passphraseProblem = TypedProblem<String>(passphrase)

    /** The outcome of the last quick unlock, unless it was accepted. */
    var rejection by mutableStateOf<AccessResult?>(null)
        private set
    private var isChecking = false

    /** What the user has to enter. [QuickUnlockMethod.NONE] is the passphrase. */
    val method: QuickUnlockMethod
        get() = if (quickUnlock.isUsable && !prefersPassphrase) quickUnlock.method else QuickUnlockMethod.NONE

    fun askForFingerprint() {
        if (method == QuickUnlockMethod.FINGERPRINT) check { check.check(QuickUnlockInput.Fingerprint) }
    }

    fun confirmPin() {
        val input = QuickUnlockInput.Pin(pin.take())
        check { check.check(input) }
    }

    fun confirmPassphrase() = check {
        val isRight = check.check(passphrase.text.toString())
        passphraseProblem.current = "Wrong passphrase".takeUnless { isRight }
        AccessResult.PassphraseNeeded.takeUnless { isRight }
    }

    fun usePassphrase() {
        prefersPassphrase = true
        rejection = null
    }

    private fun check(input: suspend () -> AccessResult?) {
        if (isChecking) return
        isChecking = true
        rejection = null
        scope.launch {
            val result = input()
            isChecking = false
            quickUnlock = check.quickUnlock
            rejection = result
            when (result) {
                null -> onAccepted()
                AccessResult.NotAvailable -> prefersPassphrase = true
                else -> Unit
            }
        }
    }
}
