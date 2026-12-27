package de.drehtuer.nextauth.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.SectionTitle
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_chevron_right
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        RowGroup(content)
    }

/** Between two rows, beginning below their text. */
@Composable
internal fun Line() = HorizontalDivider(Modifier.padding(start = 56.dp))

/** Leads to another screen. */
@Composable
internal fun SettingRow(
    icon: DrawableResource,
    title: String,
    text: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) = InfoRow(icon, title, text, Modifier.clickable(role = Role.Button, onClick = onClick), tint) {
    SilentIcon(Res.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Does something at once. */
@Composable
internal fun ActionRow(
    icon: DrawableResource,
    title: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.primary,
) = InfoRow(icon, title, modifier = Modifier.clickable(role = Role.Button, onClick = onClick), tint = tint)
