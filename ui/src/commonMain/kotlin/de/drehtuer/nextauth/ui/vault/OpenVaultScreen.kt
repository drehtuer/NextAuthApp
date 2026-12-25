package de.drehtuer.nextauth.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_file

private const val TITLE = "Open a KeePass file"
private const val OTHER_FILE = "Choose another file"

@Composable
internal fun OpenVaultScreen(model: OpenVaultModel, onBack: () -> Unit, onOtherFile: () -> Unit) {
    val problem = model.problem
    when {
        model.isBusy -> Waiting("Opening the vault…", "Files from other apps can take a few seconds.", TITLE)
        problem == null || problem is VaultProblem.NotSaved -> PassphraseOfFile(model, onBack, onOtherFile)
        else -> ScreenFrame(TITLE, onBack) {
            LargeCard(Res.drawable.ic_file, problem.notice) { MainButton(OTHER_FILE, Modifier, onClick = onOtherFile) }
        }
    }
}

@Composable
private fun PassphraseOfFile(model: OpenVaultModel, onBack: () -> Unit, onOtherFile: () -> Unit) = ScreenFrame(
    TITLE,
    onBack,
    bottom = {
        MainButton(
            if (model.problem == null) "Open" else "Try again",
            isEnabled = model.passphrase.text.isNotEmpty(),
            onClick = model::open,
        )
    },
) {
    val focus = remember { FocusRequester() }
    // A device that types the passphrase can start at once.
    LaunchedEffect(model) { focus.requestFocus() }
    model.problem?.let { ProblemBanner(it.notice) }
    RowGroup { InfoRow(Res.drawable.ic_file, model.fileName, "From this phone. The original stays unchanged.") }
    SecretField(
        "Passphrase of this file",
        model.passphrase,
        Modifier.focusRequester(focus),
        model.passphraseProblem.current?.notice?.title,
        onEnter = model::open,
    )
    PlainButton(OTHER_FILE, onClick = onOtherFile)
}
