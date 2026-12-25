package de.drehtuer.nextauth.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Asks before something is done.
 *
 * @param cancel the button with which nothing changes. It comes first.
 * @param confirm the button that names what happens
 */
@Composable
internal fun Question(
    title: String,
    cancel: String,
    onCancel: () -> Unit,
    confirm: @Composable () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) = AlertDialog(
    onDismissRequest = onCancel,
    confirmButton = confirm,
    dismissButton = { PlainButton(cancel, Modifier, onClick = onCancel) },
    icon = icon,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = content,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    textContentColor = MaterialTheme.colorScheme.onSurface,
)

/** Asks before something is lost, with one sentence about it. */
@Composable
internal fun Question(
    title: String,
    text: String,
    action: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    cancel: String = "Cancel",
) = Question(title, cancel, onCancel, confirm = { DangerButton(action, onClick = onConfirm) }) { Text(text) }
