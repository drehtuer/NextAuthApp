package de.drehtuer.nextauth.ui.vault

import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.Waiting

private const val TITLE = "Create a vault"

@Composable
internal fun CreateVaultScreen(model: CreateVaultModel, onBack: () -> Unit) {
    if (model.isBusy) {
        Waiting("Creating your vault…", "This takes about a second.", TITLE)
        return
    }
    ScreenFrame(
        TITLE,
        onBack,
        bottom = {
            MainButton(
                if (model.problem == null) "Create the vault" else "Try again",
                isEnabled = model.new.isEntered,
                onClick = model::create,
            )
        },
    ) {
        model.problem?.let { ProblemBanner(it.notice) }
        PassphraseReminder()
        NewPassphraseFields(model.new, "Passphrase", "Repeat the passphrase", model::create)
    }
}
