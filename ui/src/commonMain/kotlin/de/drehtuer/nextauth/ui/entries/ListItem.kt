package de.drehtuer.nextauth.ui.entries

import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.countEntriesBelow
import de.drehtuer.nextauth.domain.vault.entriesIn
import de.drehtuer.nextauth.domain.vault.favourites
import de.drehtuer.nextauth.domain.vault.foldersIn
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.search
import java.util.UUID

/** What is below each other in the list. */
internal sealed interface ListItem {
    /** Finds the item again after a change. */
    val key: String

    data object FavouritesTitle : ListItem {
        override val key = "favourites"
    }

    data object FoldersTitle : ListItem {
        override val key = "folders"
    }

    /** Folders beside each other. */
    data class Folders(val tiles: List<FolderTile>) : ListItem {
        override val key = tiles.first().id.toString()
    }

    data object EntriesTitle : ListItem {
        override val key = "entries"
    }

    /** How many entries were found. */
    data class Found(val count: Int) : ListItem {
        override val key = "found"
    }

    /**
     * An entry within its group.
     *
     * @property folder the name of its folder, if this has to be shown
     */
    data class Row(
        val entry: VaultEntry,
        val isOnTop: Boolean,
        val folder: String?,
        val isFirst: Boolean,
        val isLast: Boolean,
    ) : ListItem {
        val place = EntryPlace(entry.id, isOnTop)
        override val key = "${entry.id} $isOnTop"

        override fun toString(): String = "Row($place)"
    }
}

/** A folder with the number of entries in it and in the folders there. */
internal data class FolderTile(val id: UUID, val name: String, val count: Int) {
    override fun toString(): String = "FolderTile($id)"
}

/**
 * What is in [folder], and above it the favourites if it is the top level. The entries only have a title if there is
 * something else above them.
 *
 * @param columns how many folders are beside each other
 */
internal fun Vault.folderItems(folder: UUID, order: SortOrder, columns: Int): List<ListItem> = buildList {
    val favourites = if (folder == topLevel.id) favourites() else emptyList()
    if (favourites.isNotEmpty()) add(ListItem.FavouritesTitle)
    addAll(rows(favourites, isOnTop = true) { folderName(it) })
    val folders = foldersIn(folder, order).map { FolderTile(it.id, it.name, countEntriesBelow(it.id)) }
    if (folders.isNotEmpty()) add(ListItem.FoldersTitle)
    addAll(folders.chunked(columns).map(ListItem::Folders))
    val entries = entriesIn(folder, order)
    if (isNotEmpty() && entries.isNotEmpty()) add(ListItem.EntriesTitle)
    addAll(rows(entries, isOnTop = false) { null })
}

/** The entries that can be selected in [folder], or in all folders but [target] if entries are selected for that. */
internal fun Vault.selectableItems(folder: UUID, target: UUID?, order: SortOrder): List<ListItem> {
    val entries = if (target == null) {
        rows(entriesIn(folder, order), isOnTop = false) { null }
    } else {
        rows(listedEntries().filter { it.folder != target }, isOnTop = false) { folderName(it) }
    }
    return listOf(ListItem.EntriesTitle) + entries
}

/** The entries that contain [text], and how many there are. */
internal fun Vault.foundItems(text: String): List<ListItem> {
    val entries = search(text)
    return listOf(ListItem.Found(entries.size)) + rows(entries, isOnTop = false) { folderName(it) }
}

/** The name of the folder that [entry] is in, or null for the top level. */
private fun Vault.folderName(entry: VaultEntry): String? =
    folders.find { it.id == entry.folder && it.parent != null }?.name

private fun rows(entries: List<VaultEntry>, isOnTop: Boolean, folder: (VaultEntry) -> String?) =
    entries.mapIndexed { index, entry ->
        ListItem.Row(entry, isOnTop, folder(entry), isFirst = index == 0, isLast = index == entries.lastIndex)
    }
