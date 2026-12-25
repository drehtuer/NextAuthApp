package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.Base32
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import org.junit.jupiter.api.Test

/** Sorting, favourites and searching by the scenarios of the `entry-organisation` spec. */
class SortingTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val bin = testFolder("Recycle bin", top.id)

    private fun entry(provider: String, account: String = "alice", age: Int = 0, folder: VaultFolder = top) =
        testEntry(provider, folder.id).run {
            copy(content = content.copy(account = account), created = TEST_TIME - age.days)
        }

    private fun VaultEntry.asFavourite() = copy(content = content.copy(favourite = true))

    private fun vault(vararg entries: VaultEntry, folders: List<VaultFolder> = emptyList()) =
        Vault(listOf(top, work, bin) + folders, entries.toList(), RecycleBin(bin.id, TEST_TIME))

    private fun List<VaultEntry>.names() = map { "${it.content.provider} ${it.content.account}" }

    private fun Vault.sorted(by: EntryOrder, isDescending: Boolean = false) =
        entriesIn(top.id, SortOrder(entries = by, areEntriesDescending = isDescending)).names()

    @Test
    fun `by default, entries are sorted by provider, whatever the case`() {
        val entries = vault(entry("github"), entry("Amazon"), entry("Nextcloud")).entriesIn(top.id, SortOrder())
        assertEquals(listOf("Amazon alice", "github alice", "Nextcloud alice"), entries.names())
    }

    @Test
    fun `entries can be sorted by each criterion in both directions`() {
        val vault = vault(entry("B", "x", age = 1), entry("a", "Z", age = 3), entry("C", "y", age = 2))
        val orders = mapOf(
            EntryOrder.PROVIDER to listOf("a Z", "B x", "C y"),
            EntryOrder.ACCOUNT to listOf("B x", "C y", "a Z"),
            EntryOrder.ADDED to listOf("a Z", "C y", "B x"),
        )
        for ((order, names) in orders) {
            assertEquals(names, vault.sorted(order), "$order")
            assertEquals(names.reversed(), vault.sorted(order, isDescending = true), "$order")
        }
    }

    @Test
    fun `what is equal is sorted by the other name`() {
        val vault = vault(entry("B", "x"), entry("A", "y"), entry("A", "x"))
        assertEquals(listOf("A x", "A y", "B x"), vault.sorted(EntryOrder.PROVIDER))
        assertEquals(listOf("A x", "B x", "A y"), vault.sorted(EntryOrder.ACCOUNT))
        assertEquals(listOf("A x", "A y", "B x"), vault.sorted(EntryOrder.ADDED))
    }

    @Test
    fun `a folder has only its own entries`() {
        val vault = vault(entry("Top"), entry("Inside", folder = work), entry("Deleted", folder = bin))
        assertEquals(listOf("Top alice"), vault.entriesIn(top.id, SortOrder()).names())
        assertEquals(listOf("Inside alice"), vault.entriesIn(work.id, SortOrder()).names())
    }

    @Test
    fun `folders are sorted by themselves, without the recycle bin`() {
        val folders = listOf(
            testFolder("archive", top.id).copy(created = TEST_TIME - 1.days),
            testFolder("Zoo", top.id).copy(created = TEST_TIME - 2.days),
            testFolder("Inside", work.id),
        )
        val vault = vault(folders = folders)
        fun names(order: FolderOrder, isDescending: Boolean = false) =
            vault.foldersIn(top.id, SortOrder(folders = order, areFoldersDescending = isDescending)).map { it.name }
        assertEquals(listOf("archive", "Work", "Zoo"), names(FolderOrder.NAME))
        assertEquals(listOf("Zoo", "Work", "archive"), names(FolderOrder.NAME, isDescending = true))
        assertEquals(listOf("Zoo", "archive", "Work"), names(FolderOrder.CREATED))
        assertEquals(listOf("Work", "archive", "Zoo"), names(FolderOrder.CREATED, isDescending = true))
        assertEquals(listOf("Inside"), vault.foldersIn(work.id, SortOrder()).map { it.name })
    }

    @Test
    fun `the entries of a folder are counted with those of its folders`() {
        val inside = testFolder("Inside", work.id)
        val entries = arrayOf(entry("A"), entry("B", folder = work), entry("C", folder = inside))
        val vault = vault(*entries, folders = listOf(inside))
        assertEquals(2, vault.countEntriesBelow(work.id))
        assertEquals(1, vault.countEntriesBelow(inside.id))
        assertEquals(0, vault.countEntriesBelow(bin.id))
    }

    @Test
    fun `favourites come from every folder but the recycle bin, by provider and account`() {
        val vault = vault(
            entry("Nextcloud", folder = work).asFavourite(),
            entry("Amazon", "bob").asFavourite(),
            entry("amazon", "Alice").asFavourite(),
            entry("Other"),
            entry("Deleted", folder = bin).asFavourite(),
        )
        assertEquals(listOf("amazon Alice", "Amazon bob", "Nextcloud alice"), vault.favourites().names())
    }

    @Test
    fun `a favourite keeps its regular place`() {
        val entries = arrayOf("Nextcloud", "Amazon", "GitHub").map { entry(it, folder = work) }
        val vault = vault(entries[0].asFavourite(), entries[1], entries[2])
        val names = vault.entriesIn(work.id, SortOrder()).map { it.content.provider }
        assertEquals(listOf("Amazon", "GitHub", "Nextcloud"), names)
    }

    @Test
    fun `searching finds providers, accounts and notes in every folder, whatever the case`() {
        val noted = entry("Bank").run { copy(content = content.copy(note = "Code for GIT")) }
        val vault = vault(
            entry("GitHub", folder = work),
            noted,
            entry("Shop", "digit@example.org"),
            entry("Other"),
            entry("Git deleted", folder = bin),
        )
        assertEquals(listOf("Bank", "GitHub", "Shop"), vault.search("git").map { it.content.provider })
        assertEquals(listOf("GitHub"), vault.search("  github ").map { it.content.provider })
        assertEquals(emptyList(), vault.search("nothing"))
        assertEquals(emptyList(), vault.search("  "))
    }

    @Test
    fun `searching does not look into keys`() {
        val entry = entry("Example")
        val key = Base32.encode(checkNotNull(entry.content.parameters).key.toByteArray())
        assertEquals(emptyList(), vault(entry).search(key))
    }
}
