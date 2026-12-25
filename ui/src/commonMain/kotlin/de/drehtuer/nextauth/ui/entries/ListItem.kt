package de.drehtuer.nextauth.ui.entries

import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.favourites
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.search

/** What is below each other in the list. */
internal sealed interface ListItem {
    /** Finds the item again after a change. */
    val key: String

    data object FavouritesTitle : ListItem {
        override val key = "favourites"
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

/** Everything in the list. The entries only have a title if there is something else above them. */
internal fun Vault.listItems(): List<ListItem> = buildList {
    val favourites = favourites()
    if (favourites.isNotEmpty()) {
        add(ListItem.FavouritesTitle)
        addAll(rows(favourites, isOnTop = true) { folderName(it) })
        add(ListItem.EntriesTitle)
    }
    addAll(rows(listedEntries(), isOnTop = false) { null })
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
