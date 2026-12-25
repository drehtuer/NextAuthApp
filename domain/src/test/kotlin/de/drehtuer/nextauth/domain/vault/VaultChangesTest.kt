package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Test

class VaultChangesTest {
    private val later = TEST_TIME + 1.seconds
    private val vault = testVault()

    @Test
    fun `without a change there is nothing to count`() {
        assertEquals(0, vault.changesSince(TEST_TIME))
        assertEquals(0, vault.changesSince(TEST_TIME + 0.5.seconds))
    }

    @Test
    fun `every changed, moved, added or deleted entry or folder counts once`() {
        val (first, second, third) = vault.entries
        val (top, work, mail) = vault.folders
        val changed = vault.copy(
            entries = vault.entries.drop(3) + listOf(
                first.copy(moved = later, content = first.content.copy(modified = later)),
                second.copy(moved = later),
                third.copy(created = later),
            ),
            folders = vault.folders.drop(3) + listOf(
                top.copy(modified = later),
                work.copy(moved = later),
                mail.copy(created = later),
            ),
            deletions = vault.deletions + Deletion(UUID.randomUUID(), later),
        )
        assertEquals(7, changed.changesSince(TEST_TIME))
        assertEquals(0, changed.changesSince(later))
    }

    @Test
    fun `a new recycle bin does not count, but what is in it`() {
        val bin = checkNotNull(vault.recycleBin).folder
        val recycled = vault.copy(
            folders = vault.folders.map { if (it.id == bin) it.copy(created = later, modified = later) else it },
            entries = vault.entries.map { if (it.folder == bin) it.copy(moved = later) else it },
        )
        assertEquals(1, recycled.changesSince(TEST_TIME))
    }
}
