package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Instant

/**
 * Moves the folder [id] with everything in it to the recycle bin. If there is none yet, it is created with the ID
 * [newBin].
 */
fun Vault.withRecycledFolder(id: UUID, newBin: UUID, now: Instant): Vault {
    if (!isUserFolder(id)) return this
    val time = timeAfterContent(id, now)
    val vault = if (recycleBin != null) this else withRecycleBin(newBin, time)
    return vault.changeFolder(id) { it.movedTo(checkNotNull(vault.recycleBin).folder, time) }
}

/** Moves the folder [id] back to where it was, or to the top level if that is gone or in the recycle bin too. */
fun Vault.withRestoredFolder(id: UUID, now: Instant): Vault {
    val folder = recycledFolder(id) ?: return this
    val home = folder.previousFolder?.takeIf(::isInUse) ?: topLevel.id
    return changeFolder(id) { it.movedTo(home, timeAfterContent(id, now)) }
}

/** Deletes the folder [id] with everything in it permanently. Nothing changes if it is not in the recycle bin. */
fun Vault.withoutRecycledFolder(id: UUID, now: Instant): Vault {
    if (recycledFolder(id) == null) return this
    return without(foldersFrom(id), entriesFrom(id), now)
}

/** Deletes [folders] and [entries], and records it. */
internal fun Vault.without(folders: List<VaultFolder>, entries: List<VaultEntry>, now: Instant): Vault = copy(
    folders = this.folders - folders.toSet(),
    entries = this.entries - entries.toSet(),
    deletions = deletions + entries.map { Deletion(it.id, timeAfter(now, it)) } +
        folders.map { Deletion(it.id, timeAfter(now, it)) },
)

/** The folder [id] if it was moved to the recycle bin by itself. */
private fun Vault.recycledFolder(id: UUID): VaultFolder? =
    recycleBin?.let { bin -> folders.find { it.id == id && it.parent == bin.folder } }

private fun Vault.foldersFrom(id: UUID): List<VaultFolder> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return folders.filter { folder -> tree.pathFrom(folder.id).any { it.id == id } }
}

private fun Vault.entriesFrom(id: UUID): List<VaultEntry> {
    val ids = foldersFrom(id).map { it.id }.toSet()
    return entries.filter { it.folder in ids }
}

/** The time of a change that affects the folder [id] with everything in it. */
private fun Vault.timeAfterContent(id: UUID, now: Instant): Instant =
    (foldersFrom(id).map { timeAfter(now, it) } + entriesFrom(id).map { timeAfter(now, it) }).max()

private fun VaultFolder.movedTo(parent: UUID, time: Instant) =
    copy(parent = parent, moved = time, previousFolder = this.parent)
