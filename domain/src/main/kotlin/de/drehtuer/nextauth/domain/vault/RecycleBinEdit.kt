package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Instant

/** The name that KeePassXC gives its recycle bin. */
private const val BIN_NAME = "Recycle Bin"

/** The entries in the recycle bin, also those in folders there. The one that was deleted last comes first. */
fun Vault.recycledEntries(): List<VaultEntry> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return entries.filter { tree.recycledSince(it.folder) != null }
        .sortedWith(compareByDescending<VaultEntry> { it.moved }.thenBy { it.id })
}

/** What was moved to the recycle bin by itself. */
sealed interface RecycledItem {
    val deleted: Instant

    data class Entry(val entry: VaultEntry) : RecycledItem {
        override val deleted: Instant get() = entry.moved

        override fun toString(): String = "Entry(${entry.id})"
    }

    /** A folder with the entries in it and in the folders there. */
    data class Folder(val folder: VaultFolder, val entryCount: Int) : RecycledItem {
        override val deleted: Instant get() = folder.moved

        override fun toString(): String = "Folder(${folder.id})"
    }
}

/** What is directly in the recycle bin. What was deleted last comes first. */
fun Vault.recycledItems(): List<RecycledItem> {
    val bin = recycleBin?.folder ?: return emptyList()
    val items = folders.filter { it.parent == bin }.map { RecycledItem.Folder(it, countEntriesBelow(it.id)) } +
        entries.filter { it.folder == bin }.map(RecycledItem::Entry)
    return items.sortedByDescending { it.deleted }
}

/**
 * Moves the entry [id] to the recycle bin. If there is none yet, it is created with the ID [newBin]. Nothing changes if
 * the entry is gone or already there.
 */
fun Vault.withRecycledEntry(id: UUID, newBin: UUID, now: Instant): Vault {
    val entry = listedEntries().find { it.id == id } ?: return this
    val time = timeAfter(now, entry)
    val vault = if (recycleBin != null) this else withRecycleBin(newBin, time)
    val bin = checkNotNull(vault.recycleBin).folder
    return vault.changeEntry(id) { it.movedTo(bin, time) }
}

/** Moves the entries with these [ids] to the recycle bin, as [withRecycledEntry] does with one. */
fun Vault.withRecycledEntries(ids: Set<UUID>, newBin: UUID, now: Instant): Vault =
    ids.fold(this) { vault, id -> vault.withRecycledEntry(id, newBin, now) }

/** Moves the entry [id] back to its previous folder, or to the top level if this is gone or in the recycle bin too. */
fun Vault.withRestoredEntry(id: UUID, now: Instant): Vault {
    val entry = recycledEntries().find { it.id == id } ?: return this
    val home = entry.previousFolder?.takeIf(::isInUse) ?: topLevel.id
    return changeEntry(id) { it.movedTo(home, timeAfter(now, entry)) }
}

/** Deletes the entry [id] permanently. Nothing changes if it is not in the recycle bin. */
fun Vault.withoutRecycledEntry(id: UUID, now: Instant): Vault {
    val entry = recycledEntries().find { it.id == id } ?: return this
    return copy(entries = entries - entry, deletions = deletions + Deletion(id, timeAfter(now, entry)))
}

/** Whether there is something in the recycle bin. This can also be empty folders. */
val Vault.hasRecycled: Boolean get() = recycledEntries().isNotEmpty() || recycledFolders().isNotEmpty()

/** Deletes everything in the recycle bin permanently. The recycle bin itself stays. */
fun Vault.withEmptyRecycleBin(now: Instant): Vault = without(recycledFolders(), recycledEntries(), now)

/** The folders in the recycle bin, without itself. */
private fun Vault.recycledFolders(): List<VaultFolder> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return folders.filter { it.id != recycleBin?.folder && tree.recycledSince(it.id) != null }
}

internal fun Vault.withRecycleBin(id: UUID, time: Instant) = copy(
    folders = folders + VaultFolder(id, topLevel.id, BIN_NAME, created = time, modified = time, moved = time),
    recycleBin = RecycleBin(id, time),
)
