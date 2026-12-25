package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Test

class RecycleBinEditTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val bin = testFolder("Bin", top.id)
    private val old = testFolder("Old", bin.id)
    private val entry = testEntry("Example", work.id)
    private val inBin = testEntry("Deleted", bin.id)
    private val inOld = testEntry("In a folder", old.id).copy(moved = TEST_TIME + 1.seconds, previousFolder = old.id)
    private val vault =
        Vault(listOf(top, work, bin, old), listOf(entry, inBin, inOld), RecycleBin(bin.id, TEST_TIME))
    private val later = TEST_TIME + 1.days

    @Test
    fun `a deleted entry is in the recycle bin and no longer in the list`() {
        val deleted = vault.withRecycledEntry(entry.id, UUID.randomUUID(), later)
        val expected = entry.copy(folder = bin.id, moved = later, previousFolder = work.id)
        assertEquals(listOf(expected, inOld, inBin), deleted.recycledEntries())
        assertEquals(emptyList(), deleted.listedEntries())
        assertEquals(vault.folders, deleted.folders)
    }

    @Test
    fun `an entry was deleted when it or its folder was moved there, whichever was later`() {
        assertNull(vault.recycledAt(entry))
        assertEquals(inBin.moved, vault.recycledAt(inBin))
        assertEquals(inOld.moved, vault.recycledAt(inOld))
        val folders = listOf(top, work, bin, old.copy(moved = later))
        assertEquals(later, vault.copy(folders = folders).recycledAt(inOld))
    }

    @Test
    fun `the first deleted entry creates the recycle bin`() {
        val id = UUID.randomUUID()
        val deleted = Vault(listOf(top, work), listOf(entry)).withRecycledEntry(entry.id, id, later)
        assertEquals(RecycleBin(id, later), deleted.recycleBin)
        assertEquals(VaultFolder(id, top.id, "Recycle Bin", later, later, later), deleted.folders.last())
        assertEquals(id, deleted.entries.single().folder)
    }

    @Test
    fun `a restored entry is the same as before, in its previous folder`() {
        val restored = vault.withRecycledEntry(entry.id, bin.id, later).withRestoredEntry(entry.id, later)
        val expected = entry.copy(moved = later + 1.seconds, previousFolder = bin.id)
        assertEquals(expected, restored.listedEntries().single())
    }

    @Test
    fun `an entry whose previous folder is unknown, gone or deleted comes to the top level`() {
        for (previous in listOf(null, UUID.randomUUID(), old.id)) {
            val vault = vault.copy(entries = listOf(inBin.copy(previousFolder = previous)))
            assertEquals(top.id, vault.withRestoredEntry(inBin.id, later).entries.single().folder)
        }
    }

    @Test
    fun `one entry can be deleted permanently, with a record of it`() {
        val deleted = vault.withoutRecycledEntry(inBin.id, later)
        assertEquals(listOf(entry, inOld), deleted.entries)
        assertEquals(listOf(Deletion(inBin.id, later)), deleted.deletions)
    }

    @Test
    fun `emptying deletes entries and folders, but not the recycle bin`() {
        val empty = vault.withEmptyRecycleBin(TEST_TIME)
        assertEquals(listOf(entry), empty.entries)
        assertEquals(listOf(top, work, bin), empty.folders)
        // Later than the last change, although the clock is behind.
        val records = mapOf(inOld.id to 2, inBin.id to 1, old.id to 1).mapValues { TEST_TIME + it.value.seconds }
        assertEquals(records, empty.deletions.associate { it.id to it.time })
        assertTrue(vault.hasRecycled)
        assertTrue(vault.copy(entries = emptyList()).hasRecycled)
        assertFalse(empty.hasRecycled)
        assertEquals(empty, empty.withEmptyRecycleBin(later))
    }

    @Test
    fun `nothing changes for an entry at the wrong place`() {
        for (id in listOf(inBin.id, UUID.randomUUID())) {
            assertEquals(vault, vault.withRecycledEntry(id, UUID.randomUUID(), later))
        }
        for (id in listOf(entry.id, UUID.randomUUID())) {
            assertEquals(vault, vault.withRestoredEntry(id, later))
            assertEquals(vault, vault.withoutRecycledEntry(id, later))
        }
        assertFalse(Vault(listOf(top)).hasRecycled)
    }

    @Test
    fun `a deletion reaches the other device`() {
        val deleted = vault.withEmptyRecycleBin(later)
        assertEquals(listOf(entry.id), merge(server = deleted, phone = vault).entries.map { it.id })
        assertEquals(listOf(entry.id), merge(server = vault, phone = deleted).entries.map { it.id })
        val recycled = vault.withRecycledEntry(entry.id, bin.id, later)
        assertEquals(emptyList(), merge(server = vault, phone = recycled).listedEntries())
    }
}
