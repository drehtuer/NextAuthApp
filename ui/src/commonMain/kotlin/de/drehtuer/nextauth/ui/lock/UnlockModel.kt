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
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.ui.ScreenModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The steps of removing the vault from the phone. */
sealed interface RemovalStep {
    /** @property serverCopy what remains on Nextcloud */
    data class Warning(val serverCopy: ServerCopy) : RemovalStep

    data object Confirmation : RemovalStep

    data object Running : RemovalStep

    data object Failed : RemovalStep
}

class UnlockModel(
    private val lock: LockController,
    private val serverCopy: ServerCopyCheck,
    private val scope: CoroutineScope,
) : ScreenModel {
    val state: StateFlow<LockState> = lock.state
    val passphrase = TextFieldState()
    val pin = TextFieldState()

    /** Whether the user prefers the passphrase to quick unlock. */
    var prefersPassphrase by mutableStateOf(false)
        private set

    /** The outcome of the last quick unlock, unless it was accepted. */
    var rejection by mutableStateOf<AccessResult?>(null)
        private set
    var removal by mutableStateOf<RemovalStep?>(null)
        private set

    /** Whether a fingerprint or PIN is being checked. */
    private var isChecking = false

    /** The method for the current state, or [QuickUnlockMethod.NONE] if the passphrase has to be entered. */
    fun method(quickUnlock: QuickUnlock): QuickUnlockMethod =
        if (quickUnlock.isUsable && !prefersPassphrase) quickUnlock.method else QuickUnlockMethod.NONE

    /** Shows the system's prompt if the fingerprint is the way to unlock. */
    fun askForFingerprint() {
        val quickUnlock = (state.value as? LockState.Locked)?.quickUnlock ?: return
        if (method(quickUnlock) == QuickUnlockMethod.FINGERPRINT &&
            removal == null
        ) {
            unlock(QuickUnlockInput.Fingerprint)
        }
    }

    fun confirmPin() {
        unlock(QuickUnlockInput.Pin(pin.text.toString()))
        pin.clearText()
    }

    fun confirmPassphrase() {
        rejection = null
        scope.launch { lock.unlock(passphrase.text.toString()) }
    }

    /** Changes between quick unlock and the passphrase. */
    fun preferPassphrase(prefers: Boolean) {
        prefersPassphrase = prefers
        rejection = null
        if (!prefers) askForFingerprint()
    }

    fun askToRemove() {
        scope.launch { removal = RemovalStep.Warning(serverCopy.check()) }
    }

    fun confirmWarning() {
        removal = RemovalStep.Confirmation
    }

    fun cancelRemoval() {
        removal = null
    }

    fun remove() {
        if (removal == RemovalStep.Running) return
        removal = RemovalStep.Running
        scope.launch { removal = if (lock.remove()) null else RemovalStep.Failed }
    }

    private fun unlock(input: QuickUnlockInput) {
        if (isChecking) return
        isChecking = true
        rejection = null
        scope.launch {
            rejection = lock.unlock(input)
            isChecking = false
        }
    }
}
