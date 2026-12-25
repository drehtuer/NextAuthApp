package de.drehtuer.nextauth.ui.settings

import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.QuietBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.SuccessCard
import de.drehtuer.nextauth.ui.entries.failureNotice
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_file
import de.drehtuer.nextauth.ui.vault.NewPassphraseFields
import de.drehtuer.nextauth.ui.vault.PassphraseReminder

internal const val CHANGE_PASSPHRASE = "Change the passphrase"

@Composable
internal fun ChangePassphraseScreen(model: ChangePassphraseModel, onBack: () -> Unit) {
    if (model.isChanged) Changed(onBack) else Input(model, onBack)
}

@Composable
private fun Input(model: ChangePassphraseModel, onBack: () -> Unit) = ScreenFrame(
    CHANGE_PASSPHRASE,
    onBack,
    bottom = {
        MainButton(
            if (model.failure == null) "Change it" else "Try again",
            isEnabled = model.current.text.isNotEmpty() && model.new.isEntered,
            isBusy = model.isBusy,
            onClick = model::change,
        )
    },
) {
    model.failure?.let { ProblemBanner(it.failureNotice) }
    SecretField("Current passphrase", model.current, problem = model.currentProblem.current)
    PassphraseReminder()
    NewPassphraseFields(model.new, "New passphrase", "Repeat the new passphrase", model::change)
}

@Composable
private fun Changed(onDone: () -> Unit) =
    ScreenFrame(CHANGE_PASSPHRASE, bottom = { MainButton("Done", onClick = onDone) }) {
        SuccessCard(Notice("Your passphrase is changed", "Fingerprint or PIN work as before."))
        QuietBanner(
            Notice(
                "Older copies keep the old passphrase",
                "This also applies to files you exported. Keep the old one as long as you keep them.",
            ),
            Res.drawable.ic_file,
        )
    }
