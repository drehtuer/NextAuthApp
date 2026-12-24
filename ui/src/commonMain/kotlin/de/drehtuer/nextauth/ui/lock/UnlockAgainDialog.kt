package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.SecretField

/** Asks the user to unlock again for what [reason] says. */
@Composable
internal fun UnlockAgainDialog(model: UnlockAgainModel, reason: String, onCancel: () -> Unit) {
    // The fingerprint has its own prompt of the system.
    LaunchedEffect(model) { model.askForFingerprint() }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Unlock again") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(reason)
                if (!model.prefersPassphrase) model.quickUnlock.passphraseReason?.let { Text(it.text) }
                Input(model)
                model.problem?.let { ProblemText(it) }
                if (model.method != QuickUnlockMethod.NONE) {
                    TextButton(model::usePassphrase) { Text("Use the passphrase instead") }
                }
            }
        },
        confirmButton = {
            val confirm = when (model.method) {
                QuickUnlockMethod.FINGERPRINT -> model::askForFingerprint
                QuickUnlockMethod.PIN -> model::confirmPin
                QuickUnlockMethod.NONE -> model::confirmPassphrase
            }
            TextButton(confirm) { Text("Unlock") }
        },
        dismissButton = { TextButton(onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun Input(model: UnlockAgainModel) = when (model.method) {
    QuickUnlockMethod.FINGERPRINT -> Unit
    QuickUnlockMethod.PIN ->
        SecretField("PIN", model.pin, keyboardType = KeyboardType.NumberPassword, onEnter = model::confirmPin)
    QuickUnlockMethod.NONE -> SecretField("Passphrase", model.passphrase, onEnter = model::confirmPassphrase)
}
