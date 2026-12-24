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
import de.drehtuer.nextauth.domain.lock.checkNewPin
import de.drehtuer.nextauth.ui.ScreenModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Why the choice was not made. */
sealed interface SetupProblem {
    data class Pin(val problem: PinProblem) : SetupProblem

    /** The fingerprint was cancelled or not recognised, or the phone refused. */
    data object NotSetUp : SetupProblem
}

/**
 * @param active the method that is used until now, or null at the first start
 * @param onChosen is called after the choice was stored
 */
class QuickUnlockSetupModel(
    private val setup: QuickUnlockSetup,
    val active: QuickUnlockMethod?,
    private val scope: CoroutineScope,
    private val onChosen: () -> Unit,
) : ScreenModel {
    val pin = TextFieldState()
    val repetition = TextFieldState()

    var fingerprint by mutableStateOf(setup.fingerprint())
        private set
    var isEnteringPin by mutableStateOf(false)
        private set
    var problem by mutableStateOf<SetupProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    override val hasStepBack: Boolean get() = isEnteringPin

    /** From entering the PIN to the choice. */
    override fun stepBack() {
        isEnteringPin = false
        problem = null
        pin.clearText()
        repetition.clearText()
    }

    /** The user may have added a fingerprint in the phone's settings meanwhile. */
    fun checkFingerprint() {
        fingerprint = setup.fingerprint()
    }

    fun chooseFingerprint() {
        if (fingerprint == FingerprintSupport.AVAILABLE) choose(QuickUnlockInput.Fingerprint)
    }

    fun choosePin() {
        problem = null
        isEnteringPin = true
    }

    fun chooseNone() = choose(null)

    fun confirmPin() {
        val digits = pin.text.toString()
        problem = checkNewPin(digits, repetition.text.toString())?.let(SetupProblem::Pin)
        if (problem == null) choose(QuickUnlockInput.Pin(digits))
    }

    private fun choose(input: QuickUnlockInput?) {
        if (isBusy) return
        problem = null
        isBusy = true
        scope.launch {
            val failure = setup.choose(input)
            isBusy = false
            if (failure == null) onChosen() else problem = SetupProblem.NotSetUp
        }
    }
}
