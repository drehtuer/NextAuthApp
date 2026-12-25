package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_info
import de.drehtuer.nextauth.ui.icons.ic_warning
import org.jetbrains.compose.resources.DrawableResource

/** Something that the app tells the user. The [text] is empty if the [title] says everything. */
internal data class Notice(val title: String, val text: String)

/** Tells about a failure. A screen reader reads it when it appears. The [action] is what the user can do about it. */
@Composable
internal fun ProblemBanner(notice: Notice, action: String? = null, onAction: () -> Unit = {}) = Banner(
    notice,
    Res.drawable.ic_warning,
    MaterialTheme.colorScheme.errorContainer,
    MaterialTheme.colorScheme.onErrorContainer,
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
) {
    if (action !=
        null
    ) {
        EdgeButton(action, Modifier, color = MaterialTheme.colorScheme.onErrorContainer, onClick = onAction)
    }
}

/** Tells what the user should know, without anything being wrong. */
@Composable
internal fun InfoBanner(notice: Notice) = Banner(
    notice,
    Res.drawable.ic_info,
    MaterialTheme.colorScheme.primaryContainer,
    MaterialTheme.colorScheme.onPrimaryContainer,
)

/** Tells what is different here than usual. */
@Composable
internal fun QuietBanner(notice: Notice) = Banner(
    notice,
    Res.drawable.ic_info,
    MaterialTheme.colorScheme.surfaceContainer,
    MaterialTheme.colorScheme.onSurface,
)

/** Tells what can be lost. */
@Composable
internal fun WarningBanner(notice: Notice, icon: DrawableResource = Res.drawable.ic_warning) = Banner(
    notice,
    icon,
    MaterialTheme.colorScheme.secondaryContainer,
    MaterialTheme.colorScheme.onSecondaryContainer,
)

@Composable
private fun Banner(
    notice: Notice,
    icon: DrawableResource,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) = Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.large, background, foreground) {
    Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
        SilentIcon(icon)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(notice.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            if (notice.text.isNotEmpty()) Text(notice.text, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** Takes the place of the content of a screen that has none, with the [actions] that are possible instead. */
@Composable
internal fun LargeCard(
    icon: DrawableResource,
    notice: Notice,
    modifier: Modifier = Modifier,
    actions: @Composable ColumnScope.() -> Unit = {},
) = Surface(
    modifier.fillMaxWidth(),
    MaterialTheme.shapes.extraLarge,
    MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        SilentIcon(icon, Modifier.size(40.dp), quiet)
        Text(notice.title, style = MaterialTheme.typography.titleLarge)
        Text(notice.text, color = quiet, style = MaterialTheme.typography.bodyMedium)
        actions()
    }
}
