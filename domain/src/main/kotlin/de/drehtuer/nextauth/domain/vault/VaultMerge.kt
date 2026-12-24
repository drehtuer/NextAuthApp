package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Instant

/**
 * Joins two versions of a vault without losing changes (design.md, D7, and "Merge" in docs/architecture.adoc). Which
 * side is which matters only for what the app does not interpret: if both have the same version of something, the
 * opaque data and the order are those of the [server], because this app never changes them itself.
 */
fun merge(server: Vault, phone: Vault): Vault {
    val shared = sharedFolders(server, phone)
    val sides = listOf(server, phone).map { MergeSide(it.withFolderIds(shared)) }
    val recycleBin = sides.mapNotNull { it.vault.recycleBin }.maxWithOrNull(compareBy({ it.since }, { it.folder }))
    val folders = FolderMerge(sides, recycleBin?.folder).merge()
    val entries = EntryMerge(sides, FolderTree(folders, recycleBin?.folder)).merge()
    val existing = (folders.map { it.id } + entries.map { it.id }).toSet()
    val deletions = sides.flatMap { it.deletions.keys }.distinct().filter { it !in existing }
        .map { id -> Deletion(id, sides.mapNotNull { it.deletions[id] }.max()) }
    return Vault(folders, entries, recycleBin, deletions, server.opaque ?: phone.opaque)
}

/** One of the two vaults, with what the merge looks up in it. */
internal class MergeSide(val vault: Vault) {
    val tree = FolderTree(vault.folders, vault.recycleBin?.folder)
    val entries = vault.entries.associateBy { it.id }
    val deletions = vault.deletions.groupBy { it.id }.mapValues { (_, records) -> records.maxOf { it.time } }

    /** Whether this side has permanently deleted [id] after [lastChange] on the other side. */
    fun hasDeleted(id: UUID, lastChange: Instant): Boolean =
        id !in entries && id !in tree && deletions[id]?.let { it > lastChange } == true
}

/** The [folders] of a vault with its recycle [bin]. */
internal class FolderTree(folders: List<VaultFolder>, private val bin: UUID?) {
    private val byId = folders.associateBy { it.id }

    val topLevel: UUID = folders.first { it.parent == null }.id

    operator fun contains(id: UUID) = id in byId

    operator fun get(id: UUID): VaultFolder? = byId[id]

    /**
     * The time since when folder [id] is in the recycle bin, by itself or with a folder around it, or null if it is
     * not. It is the distant past for the recycle bin itself.
     */
    fun recycledSince(id: UUID): Instant? {
        val path = generateSequence(byId[id]) { folder -> folder.parent?.let(byId::get) }.toList()
        val depth = path.indexOfFirst { it.id == bin }
        return if (depth < 0) null else path.take(depth).maxOfOrNull { it.moved } ?: Instant.DISTANT_PAST
    }
}

/**
 * Folders with different IDs that are the same for the merge, each with the ID to use. They exist if the vaults were
 * created independently: the top levels, of which the older one is kept, and the recycle bins, of which the one set up
 * last is kept.
 */
private fun sharedFolders(a: Vault, b: Vault): Map<UUID, UUID> = buildMap {
    val (top, otherTop) = listOf(a.topLevel, b.topLevel).sortedWith(compareBy({ it.created }, { it.id }))
    if (top.id != otherTop.id) put(otherTop.id, top.id)
    val bins = listOf(a, b).mapNotNull { vault -> vault.recycleBin?.let { it to vault } }
        .sortedWith(compareBy({ (bin) -> bin.since }, { (bin) -> bin.folder }))
    if (bins.size == 2) {
        val (old, vaultOfOld) = bins.first()
        val (new, vaultOfNew) = bins.last()
        // If one side knows both folders, its user has replaced the recycle bin, and the old one is a normal folder.
        val areIndependent = vaultOfOld.folders.none { it.id == new.folder } &&
            vaultOfNew.folders.none { it.id == old.folder }
        if (areIndependent) put(old.folder, new.folder)
    }
}

private fun Vault.withFolderIds(ids: Map<UUID, UUID>): Vault {
    if (ids.isEmpty()) return this
    fun UUID.shared() = ids[this] ?: this
    val top = topLevel.id.shared()
    val bin = recycleBin?.copy(folder = recycleBin.folder.shared())
    return copy(
        // In a strange vault, the top level of the other one can be a normal folder, whose content then moves up.
        folders = folders.filter { it.parent == null || it.id.shared() != top }.map {
            it.copy(id = it.id.shared(), parent = it.parent?.shared(), previousFolder = it.previousFolder?.shared())
        },
        entries = entries.map {
            it.copy(folder = it.folder.shared(), previousFolder = it.previousFolder?.shared())
        },
        recycleBin = bin?.takeIf { it.folder != top },
    )
}
