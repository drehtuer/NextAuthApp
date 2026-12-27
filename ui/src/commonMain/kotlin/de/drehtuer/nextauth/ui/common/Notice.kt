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
import de.drehtuer.nextauth.ui.icons.ic_check
import de.drehtuer.nextauth.ui.icons.ic_info
import de.drehtuer.nextauth.ui.icons.ic_warning
import de.drehtuer.nextauth.ui.theme.LocalSyncColors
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
    if (action != null) {
        val color = MaterialTheme.colorScheme.onErrorContainer
        EdgeButton(action, Modifier.padding(top = 8.dp), color = color, onClick = onAction)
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

/** Tells that something has worked. A screen reader reads it when it appears. */
@Composable
internal fun SuccessBanner(notice: Notice) = Banner(
    notice,
    Res.drawable.ic_check,
    LocalSyncColors.current.okContainer,
    LocalSyncColors.current.onOkContainer,
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

/** Tells what is different here than usual. */
@Composable
internal fun QuietBanner(notice: Notice, icon: DrawableResource = Res.drawable.ic_info) = Banner(
    notice,
    icon,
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

/** A box with a [notice] in other colours than those of the banners above. */
@Composable
internal fun Banner(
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
) = Card(
    icon,
    notice,
    MaterialTheme.colorScheme.run { CardColors(surfaceContainer, onSurface, onSurfaceVariant) },
    modifier,
    actions,
)

/** Tells that what the screen is for has worked. */
@Composable
internal fun SuccessCard(notice: Notice, icon: DrawableResource = Res.drawable.ic_check) = Card(
    icon,
    notice,
    LocalSyncColors.current.run { CardColors(okContainer, onOkContainer, onOkContainer) },
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

private class CardColors(val background: Color, val foreground: Color, val quiet: Color)

@Composable
private fun Card(
    icon: DrawableResource,
    notice: Notice,
    colors: CardColors,
    modifier: Modifier,
    actions: @Composable ColumnScope.() -> Unit = {},
) = Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, colors.background, colors.foreground) {
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        SilentIcon(icon, Modifier.size(40.dp), colors.quiet)
        Text(notice.title, style = MaterialTheme.typography.titleLarge)
        Text(notice.text, color = colors.quiet, style = MaterialTheme.typography.bodyMedium)
        actions()
    }
}
