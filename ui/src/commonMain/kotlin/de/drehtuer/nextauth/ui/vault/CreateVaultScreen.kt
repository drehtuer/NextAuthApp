package de.drehtuer.nextauth.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.domain.vault.MIN_PASSPHRASE_LENGTH
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

@Composable
internal fun CreateVaultScreen(model: CreateVaultModel, onBack: () -> Unit) {
    ScreenFrame("Create a vault", onBack) {
        Text(
            "The passphrase protects all your entries. Nobody can recover it: without it, the vault cannot be " +
                "opened. Keep it outside this phone, and apart from your other passwords.",
        )
        SecretField(
            "Passphrase, at least $MIN_PASSPHRASE_LENGTH characters",
            model.passphrase,
        )
        SecretField("Repeat the passphrase", model.repetition, onEnter = model::create)
        CheckboxLine("I have stored the passphrase outside this phone", model.isStoredElsewhere) {
            model.isStoredElsewhere = it
        }
        model.problem?.let { ProblemText(it.text) }
        MainButton("Create", isBusy = model.isBusy, onClick = model::create)
    }
}
