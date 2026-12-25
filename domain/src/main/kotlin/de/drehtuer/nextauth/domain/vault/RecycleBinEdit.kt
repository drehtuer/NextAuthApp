package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The name that KeePassXC gives its recycle bin. */
private const val BIN_NAME = "Recycle Bin"

/** The entries in the recycle bin, also those in folders there. The one that was deleted last comes first. */
fun Vault.recycledEntries(): List<VaultEntry> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return entries.filter { tree.recycledSince(it.folder) != null }
        .sortedWith(compareByDescending<VaultEntry> { it.moved }.thenBy { it.id })
}

/** When [entry] came to the recycle bin, by itself or with a folder around it, or null if it is not there. */
fun Vault.recycledAt(entry: VaultEntry): Instant? =
    FolderTree(folders, recycleBin?.folder).recycledSince(entry.folder)?.let { maxOf(it, entry.moved) }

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

/** Moves the entry [id] back to its previous folder, or to the top level if this is gone or in the recycle bin too. */
fun Vault.withRestoredEntry(id: UUID, now: Instant): Vault {
    val entry = recycledEntries().find { it.id == id } ?: return this
    val tree = FolderTree(folders, recycleBin?.folder)
    val home = entry.previousFolder?.takeIf { it in tree && tree.recycledSince(it) == null } ?: topLevel.id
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
fun Vault.withEmptyRecycleBin(now: Instant): Vault {
    val entries = recycledEntries()
    val folders = recycledFolders()
    val records = entries.map { Deletion(it.id, timeAfter(now, it)) } +
        folders.map { Deletion(it.id, maxOf(now.inWholeSeconds(), maxOf(it.modified, it.moved) + 1.seconds)) }
    return copy(
        folders = this.folders - folders.toSet(),
        entries = this.entries - entries.toSet(),
        deletions = deletions + records,
    )
}

/** The folders in the recycle bin, without itself. */
private fun Vault.recycledFolders(): List<VaultFolder> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return folders.filter { it.id != recycleBin?.folder && tree.recycledSince(it.id) != null }
}

private fun Vault.withRecycleBin(id: UUID, time: Instant) = copy(
    folders = folders + VaultFolder(id, topLevel.id, BIN_NAME, created = time, modified = time, moved = time),
    recycleBin = RecycleBin(id, time),
)
