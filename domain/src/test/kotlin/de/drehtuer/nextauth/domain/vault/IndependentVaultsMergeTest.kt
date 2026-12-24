package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.api.Test

/** Merging two vaults that were created independently, as at the first connection with Nextcloud. */
class IndependentVaultsMergeTest {
    /** A vault with a folder, an entry in it and a recycled one, [age] minutes older than the time of the tests. */
    private class Independent(name: String, age: Int, topId: UUID = UUID.randomUUID()) {
        val created = TEST_TIME - age.minutes
        val top = testFolder(name, parent = null, topId).copy(created = created, modified = created)
        val bin = testFolder("$name bin", top.id)
        val work = testFolder("Work", top.id)
        val entry = testEntry("Example", work.id)
        val recycled = testEntry("Recycled", bin.id)
        val vault = Vault(listOf(top, work, bin), listOf(entry, recycled), RecycleBin(bin.id, created))
        val withoutBin = vault.copy(folders = listOf(top, work), entries = listOf(entry), recycleBin = null)
    }

    private val old = Independent("Old", age = 2)
    private val new = Independent("New", age = 1)

    private fun merged(a: Vault, b: Vault): Vault {
        val result = merge(a, b)
        assertEquals(result.inAnyOrder(), merge(b, a).inAnyOrder())
        for (source in listOf(a, b)) {
            assertEquals(result, merge(result, source))
            assertEquals(result.inAnyOrder(), merge(source, result).inAnyOrder())
        }
        return result
    }

    @Test
    fun `all entries and folders of both exist, also those with the same name`() {
        val result = merged(old.vault, new.vault)
        assertEquals(setOf(old.entry, old.recycled, new.entry, new.recycled).map { it.id }.toSet(), result.ids())
        for (side in listOf(old, new)) {
            assertEquals(side.entry, result.entries.single { it.id == side.entry.id })
            val work = result.folders.single { it.id == side.work.id }
            assertEquals(side.work.copy(parent = old.top.id), work)
        }
    }

    @Test
    fun `there is one top level, with the ID of the older vault and the last name`() {
        val result = merged(old.vault, new.vault)
        assertEquals(old.top.id, result.topLevel.id)
        assertEquals("New", result.topLevel.name)
        assertEquals(old.created, result.topLevel.created)
    }

    @Test
    fun `the recycle bin that was set up last takes in the content of the other one`() {
        val result = merged(old.vault, new.vault)
        assertEquals(new.vault.recycleBin, result.recycleBin)
        assertEquals(setOf(old.top, old.work, new.work, new.bin).map { it.id }.toSet(), result.folderIds())
        val recycled = result.entries.filter { it.folder == new.bin.id }.map { it.id }.toSet()
        assertEquals(setOf(old.recycled.id, new.recycled.id), recycled)
    }

    @Test
    fun `a single recycle bin or none is no problem`() {
        assertEquals(old.vault.recycleBin, merged(old.vault, new.withoutBin).recycleBin)
        assertEquals(new.vault.recycleBin, merged(old.withoutBin, new.vault).recycleBin)
        assertNull(merged(old.withoutBin, new.withoutBin).recycleBin)
    }

    @Test
    fun `places before a move lead to the folders that were kept`() {
        val moved = old.entry.copy(folder = old.top.id, previousFolder = old.bin.id)
        val folder = new.work.copy(previousFolder = new.top.id)
        val a = old.vault.copy(entries = listOf(moved))
        val b = new.vault.copy(folders = listOf(new.top, folder, new.bin))
        val result = merged(a, b)
        assertEquals(new.bin.id, result.entries.single { it.id == moved.id }.previousFolder)
        assertEquals(old.top.id, result.folders.single { it.id == folder.id }.previousFolder)
    }

    @Test
    fun `a third device that knows only one of the vaults joins later`() {
        val both = merged(old.vault, new.vault)
        val added = testEntry("Added", new.top.id)
        val result = merged(both, new.vault.copy(entries = new.vault.entries + added))
        assertEquals(both.ids() + added.id, result.ids())
        assertEquals(both.folderIds(), result.folderIds())
        assertEquals(old.top.id, result.entries.single { it.id == added.id }.folder)
    }

    @Test
    fun `the top level of one vault can be a normal folder or the recycle bin of the other`() {
        val asFolder = Independent("Other", age = 3)
        val folder = testFolder("Was a top level", asFolder.top.id, new.top.id)
        val inside = testEntry("Inside", folder.id)
        val vault = asFolder.vault.copy(
            folders = asFolder.vault.folders + folder,
            entries = asFolder.vault.entries + inside,
        )
        val result = merged(vault, new.vault)
        assertEquals(asFolder.top.id, result.topLevel.id)
        assertEquals(folder.id, result.entries.single { it.id == inside.id }.folder)
        assertEquals(asFolder.top.id, result.folders.single { it.id == new.work.id }.parent)
        assertEquals(vault.entries.size + new.vault.entries.size, result.entries.size)

        val asBin = vault.copy(recycleBin = RecycleBin(folder.id, TEST_TIME))
        val recycled = merged(asBin, new.vault)
        assertEquals(asBin.recycleBin, recycled.recycleBin)
        assertEquals(folder.id, recycled.entries.single { it.id == new.recycled.id }.folder)
    }

    @Test
    fun `nothing is lost whatever the vaults contain`() {
        for (seed in 0 until SEEDS) {
            val changes = RandomChanges(Random(seed))
            val (a, b) = List(2) { changes.change(changes.newVault(), count = 10) }
            val result = merged(a, b)
            assertEquals(a.ids() + b.ids(), result.ids(), "Seed $seed")
            val replaced = setOfNotNull(a.topLevel.id, b.topLevel.id, a.recycleBin?.folder, b.recycleBin?.folder)
            assertEquals(a.folderIds() + b.folderIds() - replaced, result.folderIds() - replaced, "Seed $seed")
        }
    }

    private fun Vault.ids() = entries.map { it.id }.toSet()

    private fun Vault.folderIds() = folders.map { it.id }.toSet()

    private companion object {
        const val SEEDS = 5000
    }
}
