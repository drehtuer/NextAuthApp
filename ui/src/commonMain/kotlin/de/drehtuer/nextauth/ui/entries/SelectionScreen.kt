package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.TopBar
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_move
import de.drehtuer.nextauth.ui.icons.ic_select
import java.util.UUID

/** The entries of [folder] while the user selects some of them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionScreen(
    model: EntryListModel,
    vault: Vault,
    folder: VaultFolder,
    order: SortOrder,
    selected: Set<UUID>,
) {
    val selection = model.selection
    val items = remember(vault, folder, order, selection.target) {
        vault.selectableItems(folder.id, selection.target, order)
    }
    Scaffold(
        topBar = {
            val colors = MaterialTheme.colorScheme.run {
                TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryContainer,
                    navigationIconContentColor = onPrimaryContainer,
                    titleContentColor = onPrimaryContainer,
                    actionIconContentColor = onPrimaryContainer,
                )
            }
            TopBar("${selected.size} selected", model::stepBack, isClosed = true, "Stop selecting", colors) {
                val isAny = selected.isNotEmpty()
                IconAction(
                    Res.drawable.ic_move,
                    "Move to a folder",
                    isEnabled = isAny,
                    onClick = selection::chooseDestination,
                )
                IconAction(Res.drawable.ic_delete, "Delete", isEnabled = isAny) { selection.isDeleting = true }
                IconAction(Res.drawable.ic_select, "Select all") {
                    selection.selectAll(items.filterIsInstance<ListItem.Row>().map { it.entry.id }.toSet())
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ListFailure(model.change)
            ItemList(items) { item ->
                SelectableRow(item.entry.content, item.entry.id in selected, item.folder) {
                    selection.toggle(item.entry.id)
                }
            }
        }
    }
    if (selection.isMoving) MoveSheet(selection, model.folders, vault, selected.size)
    if (selection.isDeleting) DeleteSelected(selection, selected.size)
}

@Composable
private fun DeleteSelected(selection: SelectionModel, count: Int) = Question(
    "Delete ${entriesText(count)}?",
    "Delete",
    selection::delete,
    { selection.isDeleting = false },
    cancel = if (count == 1) "Keep it" else "Keep them",
) {
    Text(
        if (count == 1) {
            "It goes to the recycle bin, and you can restore it from there."
        } else {
            "They go to the recycle bin, and you can restore them from there."
        },
    )
    WarningBanner(
        Notice(
            "Two-factor login stays on",
            "The websites will still ask for a code. Turn it off there first, or you may no longer be able to log in.",
        ),
    )
}
