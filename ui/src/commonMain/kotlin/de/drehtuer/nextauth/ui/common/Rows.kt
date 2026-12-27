package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource

/** Rows that belong together, on a common ground. */
@Composable
internal fun RowGroup(content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainer) {
        Column(content = content)
    }

/** What is known about something, with its [label] above. Nothing if there is no [text]. */
@Composable
internal fun DetailRow(
    label: String,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable () -> Unit = {},
) {
    if (text.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 12.dp, bottom = 8.dp).semantics(true) {}) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
            )
            Text(text, color = color, style = MaterialTheme.typography.bodyLarge)
        }
        trailing()
    }
}

/** A row with an [icon], a [title] and a [text] below it. */
@Composable
internal fun InfoRow(
    icon: DrawableResource,
    title: String,
    text: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    trailing: @Composable () -> Unit = {},
) = Row(
    modifier.fillMaxWidth().heightIn(min = if (text == null) 56.dp else 64.dp).padding(16.dp, 8.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    SilentIcon(icon, tint = tint)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (text != null) {
            Text(
                text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    trailing()
}
