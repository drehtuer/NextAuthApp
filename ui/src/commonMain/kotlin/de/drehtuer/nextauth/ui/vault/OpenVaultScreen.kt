package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

@Composable
internal fun OpenVaultScreen(model: OpenVaultModel, onBack: () -> Unit, onOtherFile: () -> Unit) {
    var isVisible by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    ScreenFrame("Open a vault", onBack) {
        // A device that types the passphrase can start at once.
        LaunchedEffect(model) { focus.requestFocus() }
        Text(model.fileName)
        Text("The app makes its own copy. The file itself is not changed.")
        SecretField(
            "Passphrase",
            model.passphrase,
            Modifier.focusRequester(focus),
            isVisible,
            onEnter = model::open,
        )
        CheckboxLine("Show the passphrase", isVisible) { isVisible = it }
        model.problem?.let { ProblemText(it.text) }
        MainButton("Open", model.isBusy, "Opening the vault", model::open)
        if (!model.isBusy) {
            OutlinedButton(onOtherFile, Modifier.fillMaxWidth()) { Text("Choose another file") }
        }
    }
}
