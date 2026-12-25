package de.drehtuer.nextauth.ui.vault

import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.domain.vault.MIN_PASSPHRASE_LENGTH
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_key

private const val TITLE = "Create a vault"

private val reminder = Notice(
    "Nobody can reset this passphrase",
    "Without it, your codes are lost. Write it down or store it outside this phone, apart from your other passwords.",
)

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
                isEnabled = model.passphrase.text.isNotEmpty() && model.repetition.text.isNotEmpty(),
                onClick = model::create,
            )
        },
    ) {
        model.problem?.let { ProblemBanner(it.notice) }
        WarningBanner(reminder, Res.drawable.ic_key)
        val problem = model.passphraseProblem.current
        SecretField(
            "Passphrase",
            model.passphrase,
            problem = tooShort(model.passphrase.text).takeIf { problem == PassphraseProblem.TOO_SHORT },
            hint = "At least $MIN_PASSPHRASE_LENGTH characters. Four random words work well.",
        )
        SecretField(
            "Repeat the passphrase",
            model.repetition,
            problem = "The two passphrases are different".takeIf { problem == PassphraseProblem.DIFFERENT },
            onEnter = model::create,
        )
        CheckboxLine(
            "I have stored it outside this phone",
            model.isStoredElsewhere,
            "Confirm this to go on".takeIf { model.isConfirmationMissing },
            model::confirm,
        )
    }
}

private fun tooShort(passphrase: CharSequence): String {
    val length = Character.codePointCount(passphrase, 0, passphrase.length)
    return "Too short: $length of at least $MIN_PASSPHRASE_LENGTH characters"
}
