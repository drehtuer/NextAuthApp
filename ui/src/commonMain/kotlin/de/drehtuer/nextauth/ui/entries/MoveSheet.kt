package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_add
import de.drehtuer.nextauth.ui.icons.ic_folder
import de.drehtuer.nextauth.ui.icons.ic_top_level
import org.jetbrains.compose.resources.DrawableResource

/** Lets the user choose where the [count] selected entries go to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveSheet(selection: SelectionModel, folders: FoldersModel, vault: Vault, count: Int) = ModalBottomSheet(
    selection::cancelMoving,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
        Text(
            "Move ${entriesText(count)} to",
            Modifier.padding(vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        // The button stays visible, however many folders there are.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.background) {
                Column(Modifier.selectableGroup()) {
                    val topLevel = vault.topLevel.id
                    Destination(Res.drawable.ic_top_level, "Top level", 0, selection.destination == topLevel) {
                        selection.destination = topLevel
                    }
                    for (folder in vault.folderChoices()) {
                        val depth = folder.path.size - 1
                        Destination(
                            Res.drawable.ic_folder,
                            folder.path.last(),
                            depth,
                            selection.destination == folder.id,
                        ) { selection.destination = folder.id }
                    }
                }
            }
            PlainButton(NEW_FOLDER, Modifier, Res.drawable.ic_add) {
                folders.create(vault.topLevel.id) { selection.destination = it }
            }
        }
        MainButton("Move here", isEnabled = selection.destination != null, onClick = selection::move)
    }
}

/** A place that can be chosen, [depth] folders below the top level. */
@Composable
private fun Destination(icon: DrawableResource, name: String, depth: Int, isSelected: Boolean, onSelect: () -> Unit) =
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(isSelected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 56.dp)
            // Below that, names would have no room any more.
            .padding(start = 16.dp + 32.dp * depth.coerceAtMost(MAX_DEPTH), top = 8.dp, end = 16.dp, bottom = 8.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        SilentIcon(icon)
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(isSelected, onClick = null)
    }

private const val MAX_DEPTH = 4
