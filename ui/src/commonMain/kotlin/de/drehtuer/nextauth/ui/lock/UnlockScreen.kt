package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

private const val OPENING = "Opening the vault"

@Composable
internal fun UnlockScreen(model: UnlockModel) {
    val state by model.state.collectAsState()
    ScreenFrame("NextAuth is locked") {
        when (val current = state) {
            is LockState.Locked -> Locked(model, current)
            else -> MainButton("Unlock", isBusy = true, OPENING) {}
        }
    }
    model.removal?.let { RemovalDialog(model, it) }
}

@Composable
private fun Locked(model: UnlockModel, state: LockState.Locked) {
    when (model.method(state.quickUnlock)) {
        QuickUnlockMethod.FINGERPRINT -> MainButton("Use the fingerprint", false, OPENING, model::askForFingerprint)
        QuickUnlockMethod.PIN -> PinInput(model)
        QuickUnlockMethod.NONE -> PassphraseInput(model, state)
    }
    model.rejection?.text?.let { ProblemText(it) }
    if (state.quickUnlock.isUsable) OtherWay(model, state.quickUnlock)
    TextButton(model::askToRemove, Modifier.fillMaxWidth()) { Text("Remove the vault from this phone") }
}

@Composable
private fun OtherWay(model: UnlockModel, quickUnlock: QuickUnlock) {
    val method = if (quickUnlock.method == QuickUnlockMethod.PIN) "PIN" else "fingerprint"
    TextButton({ model.preferPassphrase(!model.prefersPassphrase) }, Modifier.fillMaxWidth()) {
        Text(if (model.prefersPassphrase) "Use the $method instead" else "Use the passphrase instead")
    }
}

@Composable
private fun PinInput(model: UnlockModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    SecretField(
        "PIN",
        model.pin,
        Modifier.focusRequester(focus),
        keyboardType = KeyboardType.NumberPassword,
        onEnter = model::confirmPin,
    )
    MainButton("Unlock", false, OPENING, model::confirmPin)
}

@Composable
private fun PassphraseInput(model: UnlockModel, state: LockState.Locked) {
    var isVisible by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    state.quickUnlock.passphraseReason?.let { Text(it.text) }
    SecretField(
        "Passphrase",
        model.passphrase,
        Modifier.focusRequester(focus),
        isVisible,
        onEnter = model::confirmPassphrase,
    )
    CheckboxLine("Show the passphrase", isVisible) { isVisible = it }
    state.problemText?.let { ProblemText(it) }
    MainButton("Unlock", false, OPENING, model::confirmPassphrase)
}
