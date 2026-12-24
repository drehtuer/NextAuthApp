package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.OtpParameters
import java.util.UUID
import kotlin.time.Instant

/** Joins the entries of both sides and finds their places in the joined folders, which are in [tree]. */
internal class EntryMerge(private val sides: List<MergeSide>, private val tree: FolderTree) {
    /** An entry as one side has it. [recycled] is about the folders of that side. */
    private class Version(val entry: VaultEntry, val recycled: Boolean) {
        val lastChange = maxOf(entry.content.modified, entry.moved)
    }

    fun merge(): List<VaultEntry> = sides.flatMap { it.entries.keys }.distinct().mapNotNull { id ->
        val versions = sides.mapNotNull { side ->
            side.entries[id]?.let { Version(it, side.tree.recycledSince(it.folder) != null) }
        }
        val lastChange = versions.maxOf { it.lastChange }
        if (sides.any { it.hasDeleted(id, lastChange) }) null else merge(versions)
    }

    private fun merge(versions: List<Version>): VaultEntry {
        val entries = versions.map { it.entry }
        // Of equal versions, max and distinct take the first one, which is that of the server.
        val content = entries.map { it.content }.maxWith(VERSION_ORDER)
        val history = (entries.flatMap { it.history } + entries.map { it.content })
            .distinctBy { it.copy(opaque = null) }
            .filter { it.copy(opaque = null) != content.copy(opaque = null) }
            .sortedWith(VERSION_ORDER)
        return place(versions).copy(content = content, history = history, created = entries.minOf { it.created })
    }

    /** The entry in the folder it belongs to. The last move decides, unless it leads to the recycle bin. */
    private fun place(versions: List<Version>): VaultEntry {
        val latest = versions.maxWith(
            compareBy(
                { it.entry.moved },
                { tree.recycledSince(folderOf(it)) == null },
                { folderOf(it) },
                { it.entry.previousFolder },
            ),
        )
        val folder = folderOf(latest)
        val changedLater = tree.recycledSince(folder)?.let { folderRecycled ->
            val recycled = if (latest.recycled) maxOf(folderRecycled, latest.entry.moved) else folderRecycled
            lastChangeOutsideRecycleBin(versions, recycled)
        }
        return if (changedLater == null) {
            latest.entry.copy(folder = folder)
        } else {
            val home = folderOf(changedLater).takeIf { tree.recycledSince(it) == null } ?: tree.topLevel
            changedLater.entry.copy(folder = home, moved = changedLater.lastChange)
        }
    }

    /** The version that was changed or moved at the time [recycled] or later, on a side that had not recycled it. */
    private fun lastChangeOutsideRecycleBin(versions: List<Version>, recycled: Instant): Version? =
        versions.filter { !it.recycled && it.lastChange >= recycled }
            .maxWithOrNull(compareBy({ it.lastChange }, { folderOf(it) }, { it.entry.previousFolder }))

    private fun folderOf(version: Version): UUID = version.entry.folder.takeIf { it in tree } ?: tree.topLevel

    private companion object {
        /** By time. Versions of the same second are ordered by what they contain, so that both sides agree. */
        val VERSION_ORDER: Comparator<EntryContent> = compareBy(
            { it.modified },
            { it.provider },
            { it.account },
            { it.link },
            { it.note },
            { it.parameters?.sortText() },
            { it.favourite },
        )

        private fun OtpParameters.sortText() = "$algorithm $digits $period ${key.toByteArray().toHexString()}"
    }
}
