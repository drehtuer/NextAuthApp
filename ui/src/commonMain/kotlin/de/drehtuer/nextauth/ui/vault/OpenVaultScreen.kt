package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField

@Composable
internal fun OpenVaultScreen(model: OpenVaultModel, onBack: () -> Unit, onOtherFile: () -> Unit) {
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
            onEnter = model::open,
        )
        model.problem?.let { ProblemText(it.text) }
        MainButton("Open", isBusy = model.isBusy, onClick = model::open)
        if (!model.isBusy) {
            OutlinedButton(onOtherFile, Modifier.fillMaxWidth()) { Text("Choose another file") }
        }
    }
}
