package de.drehtuer.nextauth.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Asks before something is done. The [action] names what happens. */
@Composable
internal fun Question(title: String, text: String, action: String, onConfirm: () -> Unit, onCancel: () -> Unit) =
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onConfirm) { Text(action) } },
        dismissButton = { TextButton(onCancel) { Text("Cancel") } },
    )
