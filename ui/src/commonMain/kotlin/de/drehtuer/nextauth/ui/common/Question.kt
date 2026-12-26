package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource

/**
 * Asks before something is done.
 *
 * @param cancel the button with which nothing changes
 * @param confirm the button that names what happens. It is the last one.
 * @param other a button for another way, before the others
 * @param icon stands above the title if something is deleted for good
 * @param isCancelMain whether the button with which nothing changes is the better choice
 */
@Composable
internal fun Question(
    title: String,
    cancel: String,
    onCancel: () -> Unit,
    confirm: @Composable () -> Unit,
    other: @Composable () -> Unit = {},
    icon: DrawableResource? = null,
    isCancelMain: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) = AlertDialog(
    onDismissRequest = onCancel,
    confirmButton = confirm,
    dismissButton = {
        FlowRow(horizontalArrangement = Arrangement.End) {
            other()
            if (isCancelMain) {
                MainButton(cancel, Modifier, onClick = onCancel)
            } else {
                PlainButton(cancel, Modifier, onClick = onCancel)
            }
        }
    },
    icon = icon?.let { { SilentIcon(it, tint = MaterialTheme.colorScheme.error) } },
    title = { Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge) },
    text = { Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp), content = content) },
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    textContentColor = MaterialTheme.colorScheme.onSurface,
)

/** Asks before something is lost. The [action] names what happens. */
@Composable
internal fun Question(
    title: String,
    action: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    cancel: String = "Cancel",
    icon: DrawableResource? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Question(
    title,
    cancel,
    onCancel,
    confirm = { DangerButton(action, onClick = onConfirm) },
    icon = icon,
    content = content,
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
) = Question(title, action, onConfirm, onCancel, cancel) { Text(text) }
