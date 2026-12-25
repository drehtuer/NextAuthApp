package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Adds a folder called [name] with the [id] to [parent], or to the top level if there is no such folder any more.
 * Nothing changes without a name.
 */
fun Vault.withFolder(id: UUID, name: String, parent: UUID, now: Instant): Vault {
    val time = now.inWholeSeconds()
    val place = if (isInUse(parent)) parent else topLevel.id
    val folder = VaultFolder(id, place, name.trim(), created = time, modified = time, moved = time)
    return if (folder.name.isEmpty()) this else copy(folders = folders + folder)
}

/** Gives the folder [id] a new [name]. Nothing changes without a name, or if the folder is gone or deleted. */
fun Vault.withRenamedFolder(id: UUID, name: String, now: Instant): Vault {
    val new = name.trim()
    if (new.isEmpty() || !isUserFolder(id)) return this
    return changeFolder(id) { if (it.name == new) it else it.copy(name = new, modified = timeAfter(now, it)) }
}

/** Moves the entries with these [ids] to [folder]. Those in the recycle bin stay there. */
fun Vault.withMovedEntries(ids: Set<UUID>, folder: UUID, now: Instant): Vault {
    if (!isInUse(folder)) return this
    val moving = listedEntries().filter { it.id in ids && it.folder != folder }.map { it.id }.toSet()
    return copy(entries = entries.map { if (it.id in moving) it.movedTo(folder, timeAfter(now, it)) else it })
}

/** Whether [id] is a folder, or the top level, that is not in the recycle bin. */
internal fun Vault.isInUse(id: UUID): Boolean {
    val tree = FolderTree(folders, recycleBin?.folder)
    return id in tree && tree.recycledSince(id) == null
}

/** The folder [id], if it is not in the recycle bin or gone. */
fun Vault.usedFolder(id: UUID?): VaultFolder? = folders.find { it.id == id && isInUse(it.id) }

/** Whether the user can change the folder [id], unlike the top level and what is in the recycle bin. */
internal fun Vault.isUserFolder(id: UUID) = id != topLevel.id && isInUse(id)

internal fun Vault.changeFolder(id: UUID, change: (VaultFolder) -> VaultFolder) =
    copy(folders = folders.map { if (it.id == id) change(it) else it })

/** The time of a change to [folder], which is later than the one before even if the clock is behind. */
internal fun timeAfter(now: Instant, folder: VaultFolder): Instant =
    maxOf(now.inWholeSeconds(), maxOf(folder.modified, folder.moved) + 1.seconds)
