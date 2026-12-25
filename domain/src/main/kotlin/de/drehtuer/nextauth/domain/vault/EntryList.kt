package de.drehtuer.nextauth.domain.vault

import java.util.UUID

/** The entries that are not in the recycle bin, by provider and account. */
fun Vault.listedEntries(): List<VaultEntry> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return entries.filter { tree.recycledSince(it.folder) == null }.sortedWith(DEFAULT_ENTRY_ORDER)
}

/** The entries that are directly in [folder]. */
fun Vault.entriesIn(folder: UUID, order: SortOrder): List<VaultEntry> =
    entries.filter { it.folder == folder }.sortedWith(order.entryComparator)

/** The folders that are directly in [folder], without the recycle bin. */
fun Vault.foldersIn(folder: UUID, order: SortOrder): List<VaultFolder> =
    folders.filter { it.parent == folder && it.id != recycleBin?.folder }.sortedWith(order.folderComparator)

/** How many entries are in [folder] and in the folders there. */
fun Vault.countEntriesBelow(folder: UUID): Int {
    val tree = FolderTree(folders, recycleBin?.folder)
    return entries.count { entry -> tree.pathFrom(entry.folder).any { it.id == folder } }
}

/** The favourites of all folders. They are always sorted by provider and account. */
fun Vault.favourites(): List<VaultEntry> = listedEntries().filter { it.content.favourite }

/** The entries of all folders whose provider, account or note contains [text], or none if this is blank. */
fun Vault.search(text: String): List<VaultEntry> {
    val part = text.trim()
    if (part.isEmpty()) return emptyList()
    return listedEntries().filter { entry ->
        entry.content.run { listOf(provider, account, note) }.any { it.contains(part, ignoreCase = true) }
    }
}
