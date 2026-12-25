package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_edit
import de.drehtuer.nextauth.ui.icons.ic_folder_new
import de.drehtuer.nextauth.ui.icons.ic_more
import de.drehtuer.nextauth.ui.icons.ic_select
import de.drehtuer.nextauth.ui.icons.ic_settings
import de.drehtuer.nextauth.ui.icons.ic_sort
import de.drehtuer.nextauth.ui.navigation.Screen

/** What is needed less often in [folder]. */
internal fun menuItems(
    model: EntryListModel,
    vault: Vault,
    folder: VaultFolder,
    hasEntries: Boolean,
    actions: EntryListActions,
): List<MenuItem> = buildList {
    add(MenuItem("Sort", Res.drawable.ic_sort) { model.sorting.isOpen = true })
    if (hasEntries) {
        add(
            MenuItem("Select entries", Res.drawable.ic_select) {
                model.left()
                model.selection.start()
            },
        )
    }
    add(MenuItem(NEW_FOLDER, Res.drawable.ic_folder_new) { model.folders.create(folder.id) })
    if (folder != vault.topLevel) {
        add(MenuItem("Rename the folder", Res.drawable.ic_edit) { model.folders.rename(folder) })
        add(MenuItem("Delete the folder", Res.drawable.ic_delete) { model.folders.deleting = folder })
    }
    add(MenuItem(RECYCLE_BIN, Res.drawable.ic_delete) { actions.onOpen(Screen.RecycleBin()) })
    add(MenuItem("Settings", Res.drawable.ic_settings) { actions.onOpen(Screen.Settings) })
}

@Composable
internal fun MoreMenu(items: List<MenuItem>) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconAction(Res.drawable.ic_more, "More") { isOpen = true }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }, shape = MaterialTheme.shapes.medium) {
            for (item in items) {
                DropdownMenuItem(
                    { Text(item.text, style = MaterialTheme.typography.bodyLarge) },
                    {
                        isOpen = false
                        item.onClick()
                    },
                    leadingIcon = { SilentIcon(item.icon) },
                )
            }
        }
    }
}
