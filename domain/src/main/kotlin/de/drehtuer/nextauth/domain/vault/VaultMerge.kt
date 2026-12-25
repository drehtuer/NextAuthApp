package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Instant

/**
 * Joins two versions of a vault without losing changes (design.md, D7, and "Merge" in docs/architecture.adoc). Which
 * side is which matters only for what the app does not interpret: if both have the same version of something, the
 * opaque data and the order are those of the [server], because this app never changes them itself.
 */
fun merge(server: Vault, phone: Vault): Vault {
    val sides = listOf(server.withFoldersSharedWith(phone), phone.withFoldersSharedWith(server)).map(::MergeSide)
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

    /** The folder [id] and the ones around it, up to the top level. */
    fun pathFrom(id: UUID): List<VaultFolder> =
        generateSequence(byId[id]) { folder -> folder.parent?.let(byId::get) }.toList()

    /**
     * The time since when folder [id] is in the recycle bin, by itself or with a folder around it, or null if it is
     * not. It is the distant past for the recycle bin itself.
     */
    fun recycledSince(id: UUID): Instant? {
        val path = pathFrom(id)
        val depth = path.indexOfFirst { it.id == bin }
        return if (depth < 0) null else path.take(depth).maxOfOrNull { it.moved } ?: Instant.DISTANT_PAST
    }
}

/**
 * This vault with the folder IDs that a merge with [other] uses. Two folders have different IDs, but are the same for
 * the merge, if the vaults were created independently: the top levels, of which the older one is kept, and the recycle
 * bins, of which the one set up last is kept.
 */
private fun Vault.withFoldersSharedWith(other: Vault): Vault {
    val ids = buildMap {
        if (!keepsTopLevel(other)) put(topLevel.id, other.topLevel.id)
        if (recycleBin != null && other.recycleBin != null && losesRecycleBin(recycleBin, other, other.recycleBin)) {
            put(recycleBin.folder, other.recycleBin.folder)
        }
    }
    fun UUID.shared() = ids[this] ?: this
    return if (ids.isEmpty()) {
        this
    } else {
        copy(
            folders = folders.map {
                it.copy(id = it.id.shared(), parent = it.parent?.shared(), previousFolder = it.previousFolder?.shared())
            },
            entries = entries.map {
                it.copy(folder = it.folder.shared(), previousFolder = it.previousFolder?.shared())
            },
            recycleBin = recycleBin?.let { it.copy(folder = it.folder.shared()) },
        )
    }
}

/** If the top level of one vault is a normal folder in the other, it stays that. Otherwise the older one is kept. */
private fun Vault.keepsTopLevel(other: Vault): Boolean = when {
    topLevel.id == other.topLevel.id || hasInside(other.topLevel.id) -> true
    other.hasInside(topLevel.id) -> false
    else -> compareValuesBy(topLevel, other.topLevel, { it.created }, { it.id }) < 0
}

/** If one side knows both folders, its user has replaced the recycle bin, and the old one is a normal folder. */
private fun Vault.losesRecycleBin(bin: RecycleBin, other: Vault, otherBin: RecycleBin): Boolean =
    !hasInside(otherBin.folder) &&
        !other.hasInside(bin.folder) &&
        compareValuesBy(bin, otherBin, { it.since }, { it.folder }) < 0

private fun Vault.hasInside(id: UUID) = folders.any { it.id == id && it.parent != null }
