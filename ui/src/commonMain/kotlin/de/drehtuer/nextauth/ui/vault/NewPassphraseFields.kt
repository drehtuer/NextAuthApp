package de.drehtuer.nextauth.ui.vault

import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.domain.vault.MIN_PASSPHRASE_LENGTH
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_key

private val reminder = Notice(
    "Nobody can reset this passphrase",
    "Without it, your codes are lost. Write it down or store it outside this phone, apart from your other passwords.",
)

@Composable
internal fun PassphraseReminder() = WarningBanner(reminder, Res.drawable.ic_key)

/** The fields for a passphrase that the user chooses, called [label] and [repeatLabel]. Enter calls [onEnter]. */
@Composable
internal fun NewPassphraseFields(new: NewPassphrase, label: String, repeatLabel: String, onEnter: () -> Unit) {
    val problem = new.problem.current
    SecretField(
        label,
        new.passphrase,
        problem = when (problem) {
            PassphraseProblem.TOO_SHORT -> tooShort(new.passphrase.text)
            PassphraseProblem.USED_BEFORE -> "You have used this passphrase before. Choose a new one."
            PassphraseProblem.DIFFERENT, null -> null
        },
        hint = "At least $MIN_PASSPHRASE_LENGTH characters. Four random words work well.",
    )
    SecretField(
        repeatLabel,
        new.repetition,
        problem = "The two passphrases are different".takeIf { problem == PassphraseProblem.DIFFERENT },
        onEnter = onEnter,
    )
    CheckboxLine(
        "I have stored it outside this phone",
        new.isStoredElsewhere,
        "Confirm this to go on".takeIf { new.isConfirmationMissing },
        new::confirm,
    )
}

private fun tooShort(passphrase: CharSequence): String {
    val length = Character.codePointCount(passphrase, 0, passphrase.length)
    return "Too short: $length of at least $MIN_PASSPHRASE_LENGTH characters"
}
