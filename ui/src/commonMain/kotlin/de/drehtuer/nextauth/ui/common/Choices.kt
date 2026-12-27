package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_expand

/** One of a few short [options] beside each other, or below each other if the font is too large for that. */
@Composable
internal fun <T> Choices(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    val group = Modifier.fillMaxWidth().semantics { contentDescription = label }
    if (isFontLarge()) {
        Column(group.selectableGroup()) {
            for (option in options) RadioLine(text(option), option == selected) { onSelect(option) }
        }
        return
    }
    val colors = MaterialTheme.colorScheme.run {
        SegmentedButtonDefaults.colors(
            activeContainerColor = primaryContainer,
            activeContentColor = onPrimaryContainer,
            inactiveContainerColor = Color.Transparent,
        )
    }
    SingleChoiceSegmentedButtonRow(group) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                option == selected,
                { onSelect(option) },
                SegmentedButtonDefaults.itemShape(index, options.size),
                Modifier.heightIn(min = 48.dp),
                colors = colors,
                icon = {},
            ) { Text(text(option)) }
        }
    }
}

@Composable
private fun RadioLine(text: String, isSelected: Boolean, onSelect: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(isSelected, role = Role.RadioButton, onClick = onSelect),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    RadioButton(isSelected, onClick = null)
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

/** Looks like a field, and opens a list of [options]. */
@Composable
internal fun <T> DropdownField(
    label: String,
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
) = Box {
    var isOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.small,
        color = colors.background,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Row(
            Modifier
                .clickable(role = Role.DropdownList) { isOpen = true }
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(16.dp, 8.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                )
                Text(text(selected), style = MaterialTheme.typography.bodyLarge)
            }
            SilentIcon(Res.drawable.ic_expand, tint = colors.onSurfaceVariant)
        }
    }
    DropdownMenu(isOpen, onDismissRequest = { isOpen = false }, shape = MaterialTheme.shapes.medium) {
        for (option in options) {
            DropdownMenuItem(
                { Text(text(option), style = MaterialTheme.typography.bodyLarge) },
                {
                    isOpen = false
                    onSelect(option)
                },
            )
        }
    }
}
