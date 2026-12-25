package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.lock.QuickUnlockSetup
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.domain.lock.UnlockProof
import de.drehtuer.nextauth.domain.lock.checkNewPin
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * @param active the method that is used until now, or null at the first start
 * @param onChosen is called after the choice was stored
 */
class QuickUnlockSetupModel(
    private val setup: QuickUnlockSetup,
    private val unlockAgain: UnlockAgain,
    val active: QuickUnlockMethod?,
    private val scope: CoroutineScope,
    private val onChosen: () -> Unit,
) : ScreenModel {
    val pin = TextFieldState()
    val repetition = TextFieldState()

    var fingerprint by mutableStateOf(setup.fingerprint())
        private set

    /** What the user has marked, and will become the active method. */
    var selected by mutableStateOf(active ?: QuickUnlockMethod.FINGERPRINT)
        private set

    /** What is wrong with the new PIN. */
    val pinProblem = TypedProblem<PinProblem>(pin, repetition)
    var isEnteringPin by mutableStateOf(false)
        private set

    /** Asks the user to unlock again before the method is changed. */
    var asking by mutableStateOf<UnlockAgainModel?>(null)
        private set

    /** That the user has unlocked again, while the new PIN is entered. */
    private var proof: UnlockProof? = null

    /** The method that did not become the active one, because the user has cancelled or the phone refused. */
    var failed by mutableStateOf<QuickUnlockMethod?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    init {
        checkFingerprint()
    }

    override val hasStepBack: Boolean get() = isEnteringPin

    /** From entering the PIN to the choice. */
    override fun stepBack() {
        proof = null
        isEnteringPin = false
        failed = null
        pin.clearText()
        repetition.clearText()
    }

    /** The user may have added a fingerprint in the phone's settings meanwhile. */
    fun checkFingerprint() {
        fingerprint = setup.fingerprint()
        val isPossible = selected != QuickUnlockMethod.FINGERPRINT || fingerprint == FingerprintSupport.AVAILABLE
        if (!isPossible) selected = QuickUnlockMethod.PIN
    }

    fun select(method: QuickUnlockMethod) {
        selected = method
    }

    /** Goes on with what is selected, after the user has unlocked again if this is not the first choice. */
    fun confirm() {
        if (!setup.needsUnlock) return goOn(null)
        asking = UnlockAgainModel(unlockAgain, scope) {
            // The user can have cancelled or left while the input was checked.
            if (asking != null) goOn(it)
            asking = null
        }
    }

    fun cancelAsking() {
        asking = null
    }

    /** Whoever comes back has to unlock again. */
    override fun left() {
        asking = null
        if (isEnteringPin && !isBusy) stepBack()
    }

    /** The PIN has to be entered first. */
    private fun goOn(proof: UnlockProof?) = when (selected) {
        QuickUnlockMethod.FINGERPRINT -> choose(QuickUnlockInput.Fingerprint, proof)
        QuickUnlockMethod.PIN -> {
            failed = null
            this.proof = proof
            isEnteringPin = true
        }
        QuickUnlockMethod.NONE -> choose(null, proof)
    }

    fun confirmPin() {
        val digits = pin.text.toString()
        pinProblem.current = checkNewPin(digits, repetition.text.toString())
        if (pinProblem.current == null) choose(QuickUnlockInput.Pin(digits), proof)
    }

    private fun choose(input: QuickUnlockInput?, proof: UnlockProof?) {
        if (isBusy) return
        failed = null
        isBusy = true
        scope.launch {
            val failure = setup.choose(input, proof)
            isBusy = false
            if (failure == null) onChosen() else failed = selected
        }
    }
}
