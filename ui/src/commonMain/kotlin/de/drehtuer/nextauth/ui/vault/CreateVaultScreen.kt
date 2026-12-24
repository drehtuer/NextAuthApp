package de.drehtuer.nextauth.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.MIN_PASSPHRASE_LENGTH
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

@Composable
internal fun CreateVaultScreen(model: CreateVaultModel, onBack: () -> Unit) {
    var isVisible by remember { mutableStateOf(false) }
    ScreenFrame("Create a vault", onBack) {
        Text(
            "The passphrase protects all your entries. Nobody can recover it: without it, the vault cannot be " +
                "opened. Keep it outside this phone, and apart from your other passwords.",
        )
        SecretField(
            "Passphrase, at least $MIN_PASSPHRASE_LENGTH characters",
            model.passphrase,
            isVisible = isVisible,
        )
        SecretField("Repeat the passphrase", model.repetition, isVisible = isVisible, onEnter = model::create)
        CheckboxLine("Show the passphrase", isVisible) { isVisible = it }
        CheckboxLine("I have stored the passphrase outside this phone", model.isStoredElsewhere) {
            model.isStoredElsewhere = it
        }
        model.problem?.let { ProblemText(it.text) }
        MainButton("Create", model.isBusy, "Creating the vault", model::create)
    }
}
