package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Changes vaults like users do, in every way the app and other KeePass apps offer. The clocks of the devices are only a
 * few seconds apart and stand still at times, so that many changes have the same time.
 */
class RandomChanges(private val random: Random) {
    fun newVault(): Vault {
        val vault = Vault.empty(newId(), clock())
        return if (random.nextBoolean()) vault else vault.withRecycleBin()
    }

    /** This vault after some changes on one device. */
    fun change(vault: Vault, count: Int = random.nextInt(MAX_CHANGES)): Vault =
        (0 until count).fold(vault) { changed, _ -> changeOnce(changed) }

    private fun changeOnce(vault: Vault): Vault {
        val target = vault.folders.random(random).id
        val entry = vault.entries.randomOrNull(random)
        val folder = vault.folders.filter { it != vault.topLevel && it.id != vault.recycleBin?.folder }
            .randomOrNull(random)
        return when (random.nextInt(CHOICES)) {
            0, 1 -> vault.copy(entries = vault.entries + newEntry(target))
            2 -> vault.copy(folders = vault.folders + newFolder(target))
            in ENTRY_CHOICES -> if (entry == null) vault else changeEntry(vault, entry, target)
            else -> if (folder == null) vault else changeFolder(vault, folder, target)
        }
    }

    private fun changeEntry(vault: Vault, entry: VaultEntry, target: UUID): Vault = when (random.nextInt(7)) {
        0, 1, 2 -> vault.replace(edited(entry))
        3, 4 -> vault.replace(moved(entry, target))
        5 -> vault.withRecycleBin().run { replace(moved(entry, checkNotNull(recycleBin).folder)) }
        else -> vault.withoutAll(setOf(entry.id))
    }

    private fun changeFolder(vault: Vault, folder: VaultFolder, target: UUID): Vault = when (random.nextInt(5)) {
        0 -> vault.replace(folder.copy(name = name(), modified = later(folder.lastChange)))
        1, 2 -> vault.moveFolder(folder, target)
        3 -> vault.withRecycleBin().run { moveFolder(folder, checkNotNull(recycleBin).folder) }
        else -> vault.withoutAll(vault.contentOf(folder.id))
    }

    private fun newEntry(folder: UUID): VaultEntry {
        val now = clock()
        return testEntry(name(), folder, newId()).run {
            copy(content = content.copy(modified = now), created = now, moved = now)
        }
    }

    private fun newFolder(parent: UUID): VaultFolder {
        val now = clock()
        return testFolder(name(), parent, newId()).copy(created = now, modified = now, moved = now)
    }

    private fun edited(entry: VaultEntry) = entry.copy(
        content = entry.content.copy(
            provider = name(),
            favourite = random.nextBoolean(),
            modified = later(entry.lastChange),
        ),
        history = entry.history + entry.content,
    )

    private fun moved(entry: VaultEntry, folder: UUID) =
        entry.copy(folder = folder, moved = later(entry.lastChange), previousFolder = entry.folder)

    private fun Vault.replace(entry: VaultEntry) = copy(entries = entries.map { if (it.id == entry.id) entry else it })

    private fun Vault.replace(folder: VaultFolder) =
        copy(folders = folders.map { if (it.id == folder.id) folder else it })

    private fun Vault.moveFolder(folder: VaultFolder, parent: UUID): Vault = if (parent in contentOf(folder.id)) {
        this
    } else {
        val moved = later(lastChangeOf(contentOf(folder.id)))
        replace(folder.copy(parent = parent, moved = moved, previousFolder = folder.parent))
    }

    private fun Vault.withRecycleBin(): Vault {
        if (recycleBin != null) return this
        val bin = newFolder(topLevel.id)
        return copy(folders = folders + bin, recycleBin = RecycleBin(bin.id, bin.created))
    }

    /** The folder [id] and everything in it. */
    private fun Vault.contentOf(id: UUID): Set<UUID> {
        val inside = folders.filter { it.parent == id }.flatMap { contentOf(it.id) }
        return inside.toSet() + entries.filter { it.folder == id }.map { it.id } + id
    }

    private fun Vault.withoutAll(ids: Set<UUID>): Vault {
        val removed = ids - setOfNotNull(recycleBin?.folder)
        val now = later(lastChangeOf(ids))
        val top = topLevel.id
        return copy(
            folders = folders.filter { it.id !in removed }
                .map { if (it.parent in removed) it.copy(parent = top) else it },
            entries = entries.filter { it.id !in removed },
            deletions = deletions + removed.map { Deletion(it, now) },
        )
    }

    private fun Vault.lastChangeOf(ids: Set<UUID>): Instant =
        (folders.filter { it.id in ids }.map { it.lastChange } + entries.filter { it.id in ids }.map { it.lastChange })
            .max()

    private fun clock(): Instant = TEST_TIME + random.nextInt(CLOCK).seconds

    /** The time of a change, which is later than every change [before] to what it affects, also with a wrong clock. */
    private fun later(before: Instant) = maxOf(clock(), before + 1.seconds)

    private fun name() = ('A'..'E').random(random).toString()

    private fun newId() = UUID(random.nextLong(), random.nextLong())

    private companion object {
        const val MAX_CHANGES = 8
        const val CHOICES = 15
        val ENTRY_CHOICES = 3..9
        const val CLOCK = 20
    }
}

val VaultEntry.lastChange: Instant get() = maxOf(content.modified, moved)

val VaultFolder.lastChange: Instant get() = maxOf(modified, moved)

/** Everything in this vault that does not depend on the order in the file. */
fun Vault.inAnyOrder(): List<Any?> = listOf(folders.toSet(), entries.toSet(), deletions.toSet(), recycleBin)
