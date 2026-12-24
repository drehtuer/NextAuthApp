package de.drehtuer.nextauth.domain.vault

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

/** What has to be true for every merge. A failure names the seed, with which it can be repeated. */
class VaultMergePropertyTest {
    /** Calls [check] with two vaults that were changed independently after they were the same. */
    private fun forTwoCopies(check: (Vault, Vault) -> Unit) = forSeeds { changes ->
        val before = changes.change(changes.newVault())
        check(changes.change(before), changes.change(before))
    }

    private fun forSeeds(check: (RandomChanges) -> Unit) {
        for (seed in 0 until SEEDS) {
            try {
                check(RandomChanges(Random(seed)))
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                throw AssertionError("Seed $seed: ${e.message}", e)
            }
        }
    }

    @Test
    fun `an older copy without changes of its own changes nothing`() = forSeeds { changes ->
        val before = changes.change(changes.newVault())
        val after = changes.change(before)
        assertEquals(after, merge(after, before))
        assertEquals(after.inAnyOrder(), merge(before, after).inAnyOrder())
    }

    @Test
    fun `no entry is lost without a deletion record`() = forTwoCopies { a, b ->
        val result = merge(a, b).entries.map { it.id }.toSet()
        for ((here, there) in listOf(a to b, b to a)) {
            for (lost in here.entries.filter { it.id !in result }) {
                val inOther = there.entries.find { it.id == lost.id }
                assertEquals(null, inOther, "An entry that both sides have is lost")
                val deletion = there.deletions.filter { it.id == lost.id }.maxOf { it.time }
                assertTrue(deletion > lost.lastChange, "An entry is lost that was changed after its deletion")
            }
        }
    }

    @Test
    fun `no version of an entry is lost`() = forTwoCopies { a, b ->
        for (entry in merge(a, b).entries) {
            val before = listOf(a, b).flatMap { side -> side.entries.filter { it.id == entry.id } }
            val versions = before.flatMap { it.history + it.content }
            assertEquals(versions.toSet(), (entry.history + entry.content).toSet())
            assertEquals(versions.maxOf { it.modified }, entry.content.modified)
        }
    }

    @Test
    fun `an entry is in the recycle bin only if a side has put it or its folder there`() = forTwoCopies { a, b ->
        val result = merge(a, b)
        val recycledBefore = listOf(a, b).flatMap { side -> side.recycled().map { it.id } }.toSet()
        for (entry in result.recycled()) {
            assertTrue(entry.id in recycledBefore || result.folderIsRecycledIn(entry, a, b), "$entry was not recycled")
        }
    }

    @Test
    fun `both sides get the same content`() = forTwoCopies { a, b ->
        assertEquals(merge(a, b).inAnyOrder(), merge(b, a).inAnyOrder())
    }

    @Test
    fun `merging again changes nothing`() = forTwoCopies { a, b ->
        val result = merge(a, b)
        for (source in listOf(a, b, result)) {
            assertEquals(result, merge(result, source))
            assertEquals(result.inAnyOrder(), merge(source, result).inAnyOrder())
        }
    }

    /** This also shows that folders never form a circle, because the constructor of a vault refuses them. */
    @Test
    fun `devices that keep changing and synchronising end up with the same content`() = forSeeds { changes ->
        val before = changes.change(changes.newVault())
        var server = before
        val phones = MutableList(PHONES) { before }
        // After changes in the same second, it can take several rounds without changes until all agree.
        repeat(ROUNDS + PHONES) { round ->
            for (phone in phones.indices) {
                val changed = if (round < ROUNDS) changes.change(phones[phone]) else phones[phone]
                server = merge(server, changed)
                phones[phone] = server
            }
        }
        for (phone in phones) assertEquals(server.inAnyOrder(), phone.inAnyOrder())
    }

    private fun Vault.recycled(): List<VaultEntry> {
        val tree = FolderTree(folders, recycleBin?.folder)
        return entries.filter { tree.recycledSince(it.folder) != null }
    }

    /** Whether a folder around [entry] was recycled in one of the [sides]. */
    private fun Vault.folderIsRecycledIn(entry: VaultEntry, vararg sides: Vault): Boolean {
        val around = generateSequence(folders.find { it.id == entry.folder }) { folder ->
            folders.find { it.id == folder.parent }
        }.map { it.id }.toSet()
        return sides.any { side ->
            val tree = FolderTree(side.folders, side.recycleBin?.folder)
            around.any { it != side.recycleBin?.folder && tree.recycledSince(it) != null }
        }
    }

    private companion object {
        const val SEEDS = 10_000
        const val PHONES = 3
        const val ROUNDS = 3
    }
}
