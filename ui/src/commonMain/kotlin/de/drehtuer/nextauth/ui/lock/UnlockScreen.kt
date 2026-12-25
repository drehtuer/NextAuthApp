package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.Waiting

@Composable
internal fun UnlockScreen(model: UnlockModel) {
    val state by model.state.collectAsState()
    when (val current = state) {
        is LockState.Locked -> ScreenFrame("NextAuth is locked") { Locked(model, current) }
        else -> Waiting("Opening the vault")
    }
    model.removal?.let { RemovalDialog(model, it) }
}

@Composable
private fun Locked(model: UnlockModel, state: LockState.Locked) {
    when (model.method(state.quickUnlock)) {
        QuickUnlockMethod.FINGERPRINT -> MainButton("Use the fingerprint", onClick = model::askForFingerprint)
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
        isPassphrase = false,
        onEnter = model::confirmPin,
    )
    MainButton("Unlock", onClick = model::confirmPin)
}

@Composable
private fun PassphraseInput(model: UnlockModel, state: LockState.Locked) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    state.quickUnlock.passphraseReason?.let { Text(it.text) }
    SecretField(
        "Passphrase",
        model.passphrase,
        Modifier.focusRequester(focus),
        onEnter = model::confirmPassphrase,
    )
    state.problemText?.let { ProblemText(it) }
    MainButton("Unlock", onClick = model::confirmPassphrase)
}
