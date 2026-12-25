package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.AgainResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.domain.lock.UnlockProof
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
    private val onAccepted: (UnlockProof) -> Unit,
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
        val result = check.check(passphrase.text.toString())
        val isWrong = result == AgainResult.Rejected(AccessResult.PassphraseNeeded)
        passphraseProblem.current = "Wrong passphrase".takeIf { isWrong }
        result
    }

    fun usePassphrase() {
        prefersPassphrase = true
        rejection = null
    }

    private fun check(input: suspend () -> AgainResult) {
        if (isChecking) return
        isChecking = true
        rejection = null
        scope.launch {
            val result = input()
            isChecking = false
            quickUnlock = check.quickUnlock
            when (result) {
                is AgainResult.Accepted -> onAccepted(result.proof)
                is AgainResult.Rejected -> {
                    rejection = result.reason
                    if (result.reason == AccessResult.NotAvailable) prefersPassphrase = true
                }
            }
        }
    }
}
