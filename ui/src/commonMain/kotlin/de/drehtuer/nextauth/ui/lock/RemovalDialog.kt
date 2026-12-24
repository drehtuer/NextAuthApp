package de.drehtuer.nextauth.ui.lock

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.ui.common.Question

/** Removing the vault from the phone, in two steps because it cannot be undone. */
@Composable
internal fun RemovalDialog(model: UnlockModel, step: RemovalStep) = when (step) {
    is RemovalStep.Warning -> Question(
        "Remove the vault from this phone?",
        "This cannot be undone. ${step.serverCopy.removalText} Copies on Nextcloud or elsewhere stay, and still need " +
            "their passphrase.",
        "Continue",
        model::confirmWarning,
        model::cancelRemoval,
    )
    RemovalStep.Confirmation -> Question(
        "Remove it now?",
        "All entries and settings are deleted from this phone.",
        "Remove the vault",
        model::remove,
        model::cancelRemoval,
    )
    RemovalStep.Failed -> Question(
        "Not removed",
        "The vault is still on this phone, and opens with its passphrase.",
        "Try again",
        model::remove,
        model::cancelRemoval,
    )
    RemovalStep.Running -> AlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        text = { Text("Removing the vault") },
    )
}
