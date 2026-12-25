package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class UnlockModel(private val lock: LockController, serverCopy: ServerCopyCheck, private val scope: CoroutineScope) :
    ScreenModel {
    val state: StateFlow<LockState> = lock.state
    val passphrase = TextFieldState()
    val pin = PinInput()

    /** That the passphrase was tried. Whether it was wrong is in the [state]. */
    val triedPassphrase = TypedProblem<Unit>(passphrase)

    /** Whether the user prefers the passphrase to quick unlock. */
    var prefersPassphrase by mutableStateOf(false)
        private set

    /** The outcome of the last quick unlock, unless it was accepted. */
    var rejection by mutableStateOf<AccessResult?>(null)
        private set
    val removal = RemovalModel(lock, serverCopy, scope)

    /** The state whose damaged vault the user wants to try once more. */
    private var retried by mutableStateOf<LockState?>(null)

    /** Whether a fingerprint or PIN is being checked. */
    private var isChecking = false

    /** The method for the current state, or [QuickUnlockMethod.NONE] if the passphrase has to be entered. */
    fun method(quickUnlock: QuickUnlock): QuickUnlockMethod =
        if (quickUnlock.isUsable && !prefersPassphrase) quickUnlock.method else QuickUnlockMethod.NONE

    /** Why the vault itself does not open, unless the user wants to try again. */
    internal fun vaultNotice(state: LockState.Locked): Notice? = state.problem?.vaultNotice.takeIf { state !== retried }

    fun tryAgain() {
        retried = state.value
    }

    /** Shows the system's prompt if the fingerprint is the way to unlock. */
    fun askForFingerprint() {
        val quickUnlock = (state.value as? LockState.Locked)?.quickUnlock ?: return
        if (method(quickUnlock) == QuickUnlockMethod.FINGERPRINT &&
            removal.step == null
        ) {
            unlock(QuickUnlockInput.Fingerprint)
        }
    }

    fun confirmPin() {
        unlock(QuickUnlockInput.Pin(pin.take()))
    }

    fun confirmPassphrase() {
        rejection = null
        triedPassphrase.current = Unit
        val entered = passphrase.text.toString()
        scope.launch { lock.unlock(entered) }
    }

    /** Whoever opens the app next must not find what was typed. */
    override fun left() {
        passphrase.clearText()
        pin.take()
    }

    /** Changes between quick unlock and the passphrase. */
    fun preferPassphrase(prefers: Boolean) {
        prefersPassphrase = prefers
        rejection = null
        if (!prefers) askForFingerprint()
    }

    private fun unlock(input: QuickUnlockInput) {
        if (isChecking) return
        isChecking = true
        rejection = null
        scope.launch {
            rejection = lock.unlock(input)
            // The user can choose to try again.
            if (rejection == AccessResult.NotAvailable) prefersPassphrase = true
            isChecking = false
        }
    }
}
