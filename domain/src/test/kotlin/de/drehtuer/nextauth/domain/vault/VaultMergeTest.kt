package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.junit.jupiter.api.Test

/** The two sides start with the same vault. The times are minutes after it was created. */
class VaultMergeTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val mail = testFolder("Mail", work.id)
    private val bin = testFolder("Recycle Bin", top.id)
    private val entry = testEntry("Example", work.id)
    private val other = testEntry("Other", work.id)
    private val start = Vault(listOf(top, work, mail, bin), listOf(entry, other), RecycleBin(bin.id, TEST_TIME))

    private fun at(minute: Int): Instant = TEST_TIME + minute.minutes

    private fun Vault.entry(id: UUID) = entries.single { it.id == id }

    private fun Vault.folder(id: UUID) = folders.single { it.id == id }

    private fun Vault.changeEntry(id: UUID, change: (VaultEntry) -> VaultEntry) =
        copy(entries = entries.map { if (it.id == id) change(it) else it })

    private fun Vault.changeFolder(id: UUID, change: (VaultFolder) -> VaultFolder) =
        copy(folders = folders.map { if (it.id == id) change(it) else it })

    private fun Vault.rename(id: UUID, provider: String, minute: Int) = changeEntry(id) {
        val renamed = it.content.copy(provider = provider, modified = at(minute))
        it.copy(content = renamed, history = it.history + it.content)
    }

    private fun Vault.move(id: UUID, folder: UUID, minute: Int) =
        changeEntry(id) { it.copy(folder = folder, moved = at(minute), previousFolder = it.folder) }

    private fun Vault.moveFolder(id: UUID, parent: UUID, minute: Int) =
        changeFolder(id) { it.copy(parent = parent, moved = at(minute), previousFolder = it.parent) }

    private fun Vault.delete(id: UUID, minute: Int) = copy(
        folders = folders.filter { it.id != id },
        entries = entries.filter { it.id != id },
        deletions = deletions + Deletion(id, at(minute)),
    )

    /** Merges in both directions, checks what is true for every merge, and returns the result. */
    private fun merged(a: Vault, b: Vault): Vault {
        val result = merge(a, b)
        assertEquals(result.inAnyOrder(), merge(b, a).inAnyOrder(), "The order of the sides matters")
        for (source in listOf(a, b, result)) {
            assertEquals(result, merge(result, source), "Merging again changes something")
            assertEquals(result.inAnyOrder(), merge(source, result).inAnyOrder(), "Merging again changes something")
        }
        return result
    }

    private fun Vault.inAnyOrder() =
        listOf(folders.toSet(), entries.toSet(), deletions.toSet(), recycleBin, folders.size, entries.size)

    @Test
    fun `without changes nothing changes`() {
        assertEquals(start, merged(start, start))
        val rich = testVault()
        assertEquals(rich, merged(rich, rich))
    }

    @Test
    fun `new entries and folders of both sides are kept`() {
        val folder = testFolder("New", top.id)
        val a = start.copy(entries = start.entries + testEntry("A", top.id))
        val b = start.copy(folders = start.folders + folder, entries = start.entries + testEntry("B", folder.id))
        val result = merged(a, b)
        assertEquals(setOf("Example", "Other", "A", "B"), result.entries.map { it.content.provider }.toSet())
        assertEquals(folder.id, result.entries.single { it.content.provider == "B" }.folder)
    }

    @Test
    fun `the later change wins and the other one becomes history`() {
        val a = start.rename(entry.id, "From A", minute = 1)
        val b = start.rename(entry.id, "From B", minute = 5)
        val result = merged(a, b).entry(entry.id)
        assertEquals("From B", result.content.provider)
        assertEquals(setOf("Example", "From A"), result.history.map { it.provider }.toSet())
        assertEquals(other, merged(a, b).entry(other.id))
    }

    @Test
    fun `the history of both sides is joined in the order of time`() {
        val a = start.rename(entry.id, "1", minute = 1).rename(entry.id, "4", minute = 4)
        val b = start.rename(entry.id, "2", minute = 2).rename(entry.id, "3", minute = 3)
        val result = merged(a, b).entry(entry.id)
        assertEquals("4", result.content.provider)
        assertEquals(listOf("Example", "1", "2", "3"), result.history.map { it.provider })
    }

    @Test
    fun `two changes in the same second are decided by their content`() {
        val changes: List<(EntryContent) -> EntryContent> = listOf(
            { it.copy(provider = "Z") },
            { it.copy(account = "Z") },
            { it.copy(link = "Z") },
            { it.copy(note = "Z") },
            { it.copy(parameters = it.parameters?.copy(digits = 8)) },
            { it.copy(parameters = null) },
            { it.copy(favourite = true) },
        )
        for (change in changes) {
            val b = start.changeEntry(entry.id) { it.copy(content = change(it.content)) }
            val result = merged(start, b).entry(entry.id)
            assertEquals(setOf(entry.content, change(entry.content)), (result.history + result.content).toSet())
        }
    }

    @Test
    fun `moved here and renamed there`() {
        val a = start.move(entry.id, mail.id, minute = 1)
        val b = start.rename(entry.id, "Renamed", minute = 2)
        val result = merged(a, b).entry(entry.id)
        assertEquals("Renamed", result.content.provider)
        assertEquals(listOf(mail.id, at(1), work.id), listOf(result.folder, result.moved, result.previousFolder))
    }

    @Test
    fun `the last move decides the folder`() {
        val a = start.move(entry.id, mail.id, minute = 1)
        val b = start.move(entry.id, top.id, minute = 2)
        assertEquals(top.id, merged(a, b).entry(entry.id).folder)
        merged(a, start.move(entry.id, top.id, minute = 1))
    }

    @Test
    fun `an entry that was deleted and not changed since is gone`() {
        val result = merged(start.delete(entry.id, minute = 1), start)
        assertEquals(listOf(other), result.entries)
        assertEquals(listOf(Deletion(entry.id, at(1))), result.deletions)
    }

    @Test
    fun `an entry that was deleted and changed at the same time or later is kept`() {
        val deleted = start.delete(entry.id, minute = 1)
        for (minute in 1..2) {
            val result = merged(deleted, start.rename(entry.id, "Later", minute))
            assertEquals("Later", result.entry(entry.id).content.provider)
            assertEquals(emptyList(), result.deletions)
        }
        assertEquals(mail.id, merged(deleted, start.move(entry.id, mail.id, minute = 2)).entry(entry.id).folder)
    }

    @Test
    fun `of two deletions the last one is recorded`() {
        val result = merged(start.delete(entry.id, minute = 1), start.delete(entry.id, minute = 2))
        assertEquals(listOf(Deletion(entry.id, at(2))), result.deletions)
    }

    @Test
    fun `an old deletion record does not delete an entry that exists again`() {
        val again = start.copy(deletions = listOf(Deletion(entry.id, at(9))))
        assertEquals(start, merged(again, start))
    }

    @Test
    fun `recycled, then changed elsewhere`() {
        val a = start.move(entry.id, bin.id, minute = 1)
        val result = merged(a, start.rename(entry.id, "Edited", minute = 5)).entry(entry.id)
        assertEquals("Edited", result.content.provider)
        assertEquals(work.id, result.folder)
        assertEquals(at(5), result.moved)
    }

    @Test
    fun `changed, then recycled elsewhere`() {
        val a = start.move(entry.id, bin.id, minute = 5)
        val result = merged(a, start.rename(entry.id, "Edited", minute = 1)).entry(entry.id)
        assertEquals("Edited", result.content.provider)
        assertEquals(bin.id, result.folder)
        assertEquals(at(5), result.moved)
    }

    @Test
    fun `recycled and changed at the same time keeps the entry`() {
        val a = start.move(entry.id, bin.id, minute = 5)
        assertEquals(work.id, merged(a, start.rename(entry.id, "Edited", minute = 5)).entry(entry.id).folder)
    }

    @Test
    fun `folder recycled, entry changed elsewhere`() {
        val a = start.moveFolder(work.id, bin.id, minute = 1)
        val result = merged(a, start.rename(entry.id, "Edited", minute = 5))
        assertEquals(top.id, result.entry(entry.id).folder)
        assertEquals(work.id, result.entry(other.id).folder)
        assertEquals(bin.id, result.folder(work.id).parent)
    }

    @Test
    fun `an entry changed before its folder was recycled stays in it`() {
        val a = start.moveFolder(work.id, bin.id, minute = 5)
        val b = start.rename(entry.id, "Edited", minute = 1).move(other.id, mail.id, minute = 1)
        val result = merged(a, b)
        assertEquals(start.entries.map { it.id }.toSet(), result.entries.map { it.id }.toSet())
        assertEquals(listOf(work.id, mail.id), listOf(entry, other).map { result.entry(it.id).folder })
    }

    @Test
    fun `an entry that was recycled within a recycled folder is not returned by an older change`() {
        val a = start.moveFolder(work.id, bin.id, minute = 1).move(entry.id, mail.id, minute = 3)
        assertEquals(mail.id, merged(a, start.rename(entry.id, "Edited", minute = 2)).entry(entry.id).folder)
        assertEquals(top.id, merged(a, start.rename(entry.id, "Edited", minute = 4)).entry(entry.id).folder)
    }

    @Test
    fun `an entry added or moved to a folder after it was recycled elsewhere is at the top level`() {
        val added = testEntry("Added", work.id)
        val new = added.copy(content = added.content.copy(modified = at(5)), created = at(5), moved = at(5))
        val outside = testEntry("Outside", top.id)
        val before = start.copy(entries = start.entries + outside)
        val a = before.moveFolder(work.id, bin.id, minute = 1)
        val b = before.copy(entries = before.entries + new).move(outside.id, work.id, minute = 5)
        val result = merged(a, b)
        assertEquals(listOf(top.id, top.id), listOf(new, outside).map { result.entry(it.id).folder })
    }

    @Test
    fun `an entry that both sides recycled stays in the recycle bin`() {
        val a = start.move(entry.id, bin.id, minute = 1)
        val b = start.move(entry.id, bin.id, minute = 2).rename(entry.id, "Edited", minute = 3)
        assertEquals(bin.id, merged(a, b).entry(entry.id).folder)
    }

    @Test
    fun `folders are renamed and moved independently`() {
        val a = start.changeFolder(mail.id) { it.copy(name = "Post", modified = at(1)) }
        val b = start.moveFolder(mail.id, top.id, minute = 2)
        val result = merged(a, b).folder(mail.id)
        assertEquals(listOf("Post", top.id, at(2)), listOf(result.name, result.parent, result.moved))
        val c = start.changeFolder(mail.id) { it.copy(name = "Later", modified = at(2)) }
        assertEquals("Later", merged(a, c).folder(mail.id).name)
        merged(a, start.changeFolder(mail.id) { it.copy(name = "Same time", modified = at(1)) })
    }

    @Test
    fun `what was in a deleted folder and still exists moves to the top level`() {
        val a = start.delete(entry.id, minute = 1).delete(other.id, minute = 1).delete(mail.id, minute = 1)
            .delete(work.id, minute = 1)
        val folder = testFolder("New", work.id)
        val new = testEntry("New", mail.id)
        val b = start.copy(folders = start.folders + folder, entries = start.entries + new)
        val result = merged(a, b)
        assertEquals(setOf(top.id, bin.id, folder.id), result.folders.map { it.id }.toSet())
        assertEquals(top.id, result.folder(folder.id).parent)
        assertEquals(listOf(new.copy(folder = top.id)), result.entries)
    }

    @Test
    fun `a deleted folder that was changed later is kept`() {
        val a = start.delete(mail.id, minute = 1)
        val renamed = start.changeFolder(mail.id) { it.copy(name = "Post", modified = at(2)) }
        assertEquals("Post", merged(a, renamed).folder(mail.id).name)
        assertEquals(top.id, merged(a, start.moveFolder(mail.id, top.id, minute = 2)).folder(mail.id).parent)
    }

    @Test
    fun `of two moves that form a circle the oldest is undone`() {
        val play = testFolder("Play", top.id)
        val before = start.copy(folders = start.folders + play)
        val a = before.moveFolder(work.id, play.id, minute = 1)
        val b = before.moveFolder(play.id, mail.id, minute = 2)
        val result = merged(a, b)
        assertEquals(top.id, result.folder(work.id).parent)
        assertEquals(mail.id, result.folder(play.id).parent)
        merged(a, before.moveFolder(play.id, mail.id, minute = 1))
    }

    @Test
    fun `the recycle bin that only one side has is used`() {
        val without = start.copy(folders = listOf(top, work, mail), recycleBin = null)
        val result = merged(without, start.move(entry.id, bin.id, minute = 1))
        assertEquals(start.recycleBin, result.recycleBin)
        assertEquals(bin.id, result.entry(entry.id).folder)
        assertNull(merged(without, without).recycleBin)
    }

    @Test
    fun `the recycle bin is not lost if one side has deleted it`() {
        val a = start.copy(recycleBin = null).delete(bin.id, minute = 1)
        val result = merged(a, start.move(entry.id, bin.id, minute = 2))
        assertEquals(bin.id, result.recycleBin?.folder)
        assertEquals(bin.id, result.entry(entry.id).folder)
    }

    @Test
    fun `a recycle bin that was replaced on one side stays a folder there`() {
        val newBin = testFolder("New bin", top.id)
        val a = start.copy(folders = start.folders + newBin, recycleBin = RecycleBin(newBin.id, at(1)))
        val result = merged(a, start.move(entry.id, bin.id, minute = 2))
        assertEquals(RecycleBin(newBin.id, at(1)), result.recycleBin)
        assertEquals(bin.id, result.entry(entry.id).folder)
        assertEquals(top.id, result.folder(bin.id).parent)
    }

    @Test
    fun `of the same version the opaque data of the server is kept`() {
        val onServer = object : OpaqueData {}
        val onPhone = object : OpaqueData {}
        fun EntryContent.with(data: OpaqueData) = copy(opaque = data)
        fun Vault.with(data: OpaqueData) = copy(
            folders = folders.map { it.copy(opaque = data) },
            entries = entries.map { entry ->
                entry.copy(content = entry.content.with(data), history = entry.history.map { it.with(data) })
            },
            opaque = data,
        )
        val both = start.rename(entry.id, "Renamed", minute = 1)
        assertEquals(both.with(onServer), merge(both.with(onServer), both.with(onPhone)))
        val changed = merge(start.with(onServer), both.with(onPhone))
        assertEquals(onPhone, changed.entry(entry.id).content.opaque)
        assertEquals(onServer, changed.entry(other.id).content.opaque)
        assertEquals(onPhone, merge(start, both.with(onPhone)).opaque)
    }
}
