package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Test

/** Folders and moving by the scenarios of the `entry-organisation` spec. */
class FolderEditTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val mail = testFolder("Mail", work.id)
    private val bin = testFolder("Recycle Bin", top.id)
    private val atTop = testEntry("Top", top.id)
    private val inWork = testEntry("In work", work.id)
    private val inMail = testEntry("In mail", mail.id)
    private val recycled = testEntry("Recycled", bin.id)
    private val vault = Vault(
        listOf(top, work, mail, bin),
        listOf(atTop, inWork, inMail, recycled),
        RecycleBin(bin.id, TEST_TIME),
    )
    private val later = TEST_TIME + 1.days
    private val new = UUID.randomUUID()

    private fun Vault.folder(id: UUID) = folders.single { it.id == id }

    private fun Vault.entry(id: UUID) = entries.single { it.id == id }

    @Test
    fun `a new folder is inside of the one above it, or at the top level if that is gone`() {
        val expected = VaultFolder(new, work.id, "Customers", later, later, later)
        assertEquals(vault.folders + expected, vault.withFolder(new, " Customers ", work.id, later).folders)
        for (parent in listOf(UUID.randomUUID(), bin.id)) {
            assertEquals(top.id, vault.withFolder(new, "Customers", parent, later).folder(new).parent)
        }
    }

    @Test
    fun `only folders that are not deleted can be used`() {
        assertEquals(work, vault.usedFolder(work.id))
        for (id in listOf(null, new, bin.id)) assertEquals(null, vault.usedFolder(id))
    }

    @Test
    fun `a folder needs a name`() {
        assertEquals(vault, vault.withFolder(new, "  ", top.id, later))
        assertEquals(vault, vault.withRenamedFolder(work.id, "  ", later))
    }

    @Test
    fun `renaming keeps the place of the folder`() {
        val renamed = vault.withRenamedFolder(work.id, " Office ", later)
        assertEquals(work.copy(name = "Office", modified = later), renamed.folder(work.id))
        assertEquals(TEST_TIME + 1.seconds, vault.withRenamedFolder(work.id, "A", TEST_TIME).folder(work.id).modified)
        for (id in listOf(top.id, bin.id, new)) assertEquals(vault, vault.withRenamedFolder(id, "Office", later))
        assertEquals(vault, vault.withRenamedFolder(work.id, "Work", later))
    }

    @Test
    fun `several entries are moved at once`() {
        val moved = vault.withMovedEntries(setOf(atTop.id, inMail.id, inWork.id), work.id, later)
        assertEquals(atTop.copy(folder = work.id, moved = later, previousFolder = top.id), moved.entry(atTop.id))
        assertEquals(inMail.copy(folder = work.id, moved = later, previousFolder = mail.id), moved.entry(inMail.id))
        // It already was there.
        assertEquals(inWork, moved.entry(inWork.id))
        assertEquals(top.id, moved.withMovedEntries(setOf(atTop.id), top.id, later).entry(atTop.id).folder)
    }

    @Test
    fun `nothing is moved out of the recycle bin, or to a folder that is there or gone`() {
        assertEquals(vault, vault.withMovedEntries(setOf(recycled.id), work.id, later))
        for (folder in listOf(bin.id, new)) {
            assertEquals(vault, vault.withMovedEntries(setOf(atTop.id), folder, later))
        }
    }

    @Test
    fun `several entries are deleted at once`() {
        val deleted = Vault(listOf(top, work, mail), listOf(atTop, inWork, inMail))
            .withRecycledEntries(setOf(atTop.id, inWork.id), new, later)
        assertEquals(new, deleted.recycleBin?.folder)
        assertEquals(listOf(inMail.id), deleted.listedEntries().map { it.id })
    }

    @Test
    fun `a deleted folder takes its content with it and brings it back`() {
        val deleted = vault.withRecycledFolder(work.id, new, later)
        assertEquals(work.copy(parent = bin.id, moved = later, previousFolder = top.id), deleted.folder(work.id))
        assertEquals(listOf(atTop.id), deleted.listedEntries().map { it.id })
        assertEquals(emptyList(), deleted.foldersIn(top.id, SortOrder()))
        val folder = RecycledItem.Folder(deleted.folder(work.id), entryCount = 2)
        assertEquals(listOf(folder, RecycledItem.Entry(recycled)), deleted.recycledItems())
        val restored = deleted.withRestoredFolder(work.id, later)
        assertEquals(top.id, restored.folder(work.id).parent)
        assertEquals(later + 1.seconds, restored.folder(work.id).moved)
        assertEquals(listOf(inMail, inWork, atTop), restored.listedEntries())
    }

    @Test
    fun `the first deleted folder creates the recycle bin`() {
        val deleted = Vault(listOf(top, work), listOf(inWork)).withRecycledFolder(work.id, new, later)
        assertEquals(RecycleBin(new, later), deleted.recycleBin)
        assertEquals(new, deleted.folder(work.id).parent)
    }

    @Test
    fun `a folder is deleted later than the last change of its content`() {
        val changed = inMail.copy(content = inMail.content.copy(modified = later))
        val vault = vault.copy(entries = listOf(changed))
        val deleted = vault.withRecycledFolder(work.id, new, TEST_TIME)
        assertEquals(later + 1.seconds, deleted.folder(work.id).moved)
        // Otherwise the other device would keep the entry.
        assertEquals(emptyList(), merge(server = vault, phone = deleted).listedEntries())
    }

    @Test
    fun `a folder comes to the top level if the one above it is gone or deleted`() {
        val deleted = vault.withRecycledFolder(mail.id, new, later)
        assertEquals(work.id, deleted.withRestoredFolder(mail.id, later).folder(mail.id).parent)
        val both = deleted.withRecycledFolder(work.id, new, later)
        assertEquals(top.id, both.withRestoredFolder(mail.id, later).folder(mail.id).parent)
    }

    @Test
    fun `a folder can be deleted permanently with its content`() {
        val gone = vault.withRecycledFolder(work.id, new, later).withoutRecycledFolder(work.id, later)
        assertEquals(listOf(top, bin), gone.folders)
        assertEquals(listOf(atTop, recycled), gone.entries)
        val ids = setOf(work.id, mail.id, inWork.id, inMail.id)
        assertEquals(ids, gone.deletions.map { it.id }.toSet())
        assertTrue(gone.deletions.single { it.id == work.id }.time > later)
    }

    @Test
    fun `nothing changes for a folder at the wrong place`() {
        for (id in listOf(top.id, bin.id, new)) assertEquals(vault, vault.withRecycledFolder(id, new, later))
        for (id in listOf(work.id, bin.id, new)) {
            assertEquals(vault, vault.withRestoredFolder(id, later))
            assertEquals(vault, vault.withoutRecycledFolder(id, later))
        }
        val deleted = vault.withRecycledFolder(work.id, new, later)
        assertEquals(deleted, deleted.withRecycledFolder(work.id, new, later))
        assertEquals(deleted, deleted.withRenamedFolder(work.id, "Office", later))
    }

    @Test
    fun `the text form contains nothing of the entry`() {
        assertEquals("Entry(${recycled.id})", RecycledItem.Entry(recycled).toString())
        assertEquals("Folder(${work.id})", RecycledItem.Folder(work, 1).toString())
    }
}
