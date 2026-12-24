package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

/** @param onBack leads back from the choice, or is null at the first start */
@Composable
internal fun QuickUnlockSetupScreen(model: QuickUnlockSetupModel, onBack: (() -> Unit)?) {
    if (model.isEnteringPin) PinStep(model) else ChoiceStep(model, onBack)
}

@Composable
private fun ChoiceStep(model: QuickUnlockSetupModel, onBack: (() -> Unit)?) = ScreenFrame("Quick unlock", onBack) {
    val fingerprintProblem = model.fingerprint.problemText
    Text("Choose how to open the app on this phone. The passphrase always works as well.")
    Choice(
        "Fingerprint",
        fingerprintProblem ?: "Open the app with a fingerprint of this phone.",
        isActive = model.active == QuickUnlockMethod.FINGERPRINT,
        isEnabled = model.fingerprint == FingerprintSupport.AVAILABLE,
        onChoose = model::chooseFingerprint,
    )
    Choice(
        "PIN",
        "Weaker than the fingerprint, because others can see it. After 5 wrong attempts, only the passphrase works.",
        isActive = model.active == QuickUnlockMethod.PIN,
        onChoose = model::choosePin,
    )
    Choice(
        "None",
        "Enter the passphrase each time.",
        isActive = model.active == QuickUnlockMethod.NONE,
        onChoose = model::chooseNone,
    )
    model.problem?.let { ProblemText(it.text) }
    if (model.isBusy) CircularProgressIndicator()
}

@Composable
private fun Choice(title: String, text: String, isActive: Boolean, onChoose: () -> Unit, isEnabled: Boolean = true) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clickable(isEnabled, role = Role.Button, onClick = onChoose)
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(if (isActive) "$title (active)" else title, style = MaterialTheme.typography.titleLarge)
            Text(text)
        }
    }
}

@Composable
private fun PinStep(model: QuickUnlockSetupModel) = ScreenFrame("Choose a PIN", model::stepBack) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    Text("The PIN is only for this phone. Do not use the one that unlocks the phone.")
    SecretField(
        "PIN, at least $MIN_PIN_LENGTH digits",
        model.pin,
        Modifier.focusRequester(focus),
        keyboardType = KeyboardType.NumberPassword,
    )
    SecretField(
        "Repeat the PIN",
        model.repetition,
        keyboardType = KeyboardType.NumberPassword,
        onEnter = model::confirmPin,
    )
    model.problem?.let { ProblemText(it.text) }
    MainButton("Use this PIN", model.isBusy, "Storing the PIN", model::confirmPin)
}
