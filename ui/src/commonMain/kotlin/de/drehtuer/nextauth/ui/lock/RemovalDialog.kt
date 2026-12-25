package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.DangerButton
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.InfoBanner
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.icons.ic_delete

private const val KEEP = "Keep the vault"

/** Asks twice before the vault is removed from the phone, because it cannot be undone. */
@Composable
internal fun RemovalDialog(model: RemovalModel, step: RemovalStep, isDamaged: Boolean) = when (step) {
    is RemovalStep.Warning -> Warning(model, step.serverCopy, isDamaged)
    RemovalStep.Confirmation -> Confirmation(model)
    // The screen itself shows these.
    RemovalStep.Failed, RemovalStep.Running -> Unit
}

@Composable
private fun Warning(model: RemovalModel, serverCopy: ServerCopy, isDamaged: Boolean) = Question(
    if (isDamaged) "The vault is damaged" else "Nobody can recover the passphrase",
    KEEP,
    model::cancel,
    confirm = { EdgeButton("Go on", Modifier, onClick = model::confirmWarning) },
) {
    Text(
        if (isDamaged) {
            "You can only remove the vault from this phone and start again."
        } else {
            "If you have lost it, you can only remove the vault from this phone and start again."
        },
    )
    val loss = serverCopy.loss
    if (loss == null) InfoBanner(Notice("Everything is on your Nextcloud", "")) else WarningBanner(loss)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SilentIcon(Res.drawable.ic_cloud, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Copies on Nextcloud or elsewhere stay. They still need their passphrase.")
    }
}

@Composable
private fun Confirmation(model: RemovalModel) {
    var isUnderstood by remember { mutableStateOf(false) }
    Question(
        "Remove the vault now?",
        KEEP,
        model::cancel,
        confirm = { DangerButton("Remove the vault", isUnderstood, model::remove) },
        icon = Res.drawable.ic_delete,
    ) {
        Text(
            "Your entries, the quick unlock and the settings are deleted from this phone. This cannot be undone.",
        )
        CheckboxLine("I understand that my codes on this phone are lost", isUnderstood) { isUnderstood = it }
    }
}
