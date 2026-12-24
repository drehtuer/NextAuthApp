package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.OtpParameters
import java.util.UUID
import kotlin.time.Instant

/**
 * What a KeePass file contains but the app does not interpret, such as other fields and attachments. Only the
 * [VaultCodec] that created it can read it. It belongs to one entry, folder or vault and is complete in itself, so that
 * an entry can be moved into another vault without losing content.
 */
interface OpaqueData

/**
 * Everything in the KeePass file, as an immutable value. The folders form a tree, whose top level is the only one
 * without a parent. Both lists have the order of the file.
 *
 * KeePass stores times in whole seconds. The text forms of all types here leave out what is in the vault.
 */
data class Vault(
    val folders: List<VaultFolder>,
    val entries: List<VaultEntry> = emptyList(),
    val recycleBin: RecycleBin? = null,
    val deletions: List<Deletion> = emptyList(),
    val opaque: OpaqueData? = null,
) {
    val topLevel: VaultFolder =
        requireNotNull(folders.singleOrNull { it.parent == null }) { "There is no single top level" }

    init {
        val folderIds = folders.map { it.id }.toSet()
        require(folderIds.size == folders.size) { "Two folders have the same ID" }
        require(entries.distinctBy { it.id }.size == entries.size) { "Two entries have the same ID" }
        require(entries.all { it.folder in folderIds }) { "An entry is in no folder" }
        require(countFromTopLevel() == folders.size) { "A folder is not below the top level" }
        require(recycleBin == null || recycleBin.folder in folderIds - topLevel.id) { "The recycle bin is no folder" }
    }

    override fun toString(): String = "Vault(${folders.size} folders, ${entries.size} entries)"

    private fun countFromTopLevel(): Int {
        val children = folders.groupBy { it.parent }
        return generateSequence(listOf(topLevel)) { level ->
            level.flatMap { children[it.id].orEmpty() }.ifEmpty { null }
        }
            .sumOf { it.size }
    }

    companion object {
        private const val NAME = "NextAuth"

        /** A new vault. Other KeePass apps show the name of its top level. */
        fun empty(topLevelId: UUID, now: Instant): Vault {
            val time = now.inWholeSeconds()
            return Vault(listOf(VaultFolder(topLevelId, parent = null, NAME, time, time, time)))
        }
    }
}

/** This time as KeePass stores it, so that the open vault is the same as the stored one. */
internal fun Instant.inWholeSeconds(): Instant = Instant.fromEpochSeconds(epochSeconds)

/** A folder. [modified] is about the folder itself, not its content, and [moved] about its place in [parent]. */
data class VaultFolder(
    val id: UUID,
    val parent: UUID?,
    val name: String,
    val created: Instant,
    val modified: Instant,
    val moved: Instant,
    val previousFolder: UUID? = null,
    val opaque: OpaqueData? = null,
) {
    override fun toString(): String = "VaultFolder($id)"
}

/** An entry with its earlier versions, the oldest first. [moved] is about its place in [folder]. */
data class VaultEntry(
    val id: UUID,
    val folder: UUID,
    val content: EntryContent,
    val created: Instant,
    val moved: Instant,
    val previousFolder: UUID? = null,
    val history: List<EntryContent> = emptyList(),
) {
    override fun toString(): String = "VaultEntry($id)"
}

/** One version of an entry. Without [parameters], the entry has no code that the app supports. */
data class EntryContent(
    val provider: String,
    val account: String,
    val link: String = "",
    val note: String = "",
    val parameters: OtpParameters?,
    val favourite: Boolean = false,
    val modified: Instant,
    val opaque: OpaqueData? = null,
) {
    override fun toString(): String = "EntryContent(hidden)"
}

/** The folder that is the recycle bin, and since when. */
data class RecycleBin(val folder: UUID, val since: Instant)

/** The record that an entry or a folder was permanently deleted. */
data class Deletion(val id: UUID, val time: Instant)
