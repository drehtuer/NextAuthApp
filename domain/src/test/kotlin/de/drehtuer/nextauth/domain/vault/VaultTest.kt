package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import org.junit.jupiter.api.Test

class VaultTest {
    private val now = Instant.fromEpochSeconds(1_800_000_000)
    private val vault = testVault()

    @Test
    fun `an empty vault has only the top level`() {
        val id = UUID.randomUUID()
        val empty = Vault.empty(id, now)
        assertEquals(id, empty.topLevel.id)
        assertNull(empty.topLevel.parent)
        assertEquals(listOf(empty.topLevel), empty.folders)
        assertEquals(emptyList(), empty.entries)
        assertNull(empty.recycleBin)
        assertEquals(now, empty.topLevel.created)
    }

    @Test
    fun `the top level is the folder without a parent, wherever it is in the list`() {
        assertEquals(vault.topLevel, vault.copy(folders = vault.folders.reversed()).topLevel)
    }

    @Test
    fun `a vault needs exactly one top level`() {
        assertInvalid { vault.copy(folders = emptyList(), entries = emptyList()) }
        assertInvalid { vault.copy(folders = vault.folders + testFolder("Second", parent = null)) }
    }

    @Test
    fun `a folder has to exist for every folder and entry in it`() {
        assertInvalid { vault.copy(folders = vault.folders + testFolder("Lost", parent = UUID.randomUUID())) }
        assertInvalid { vault.copy(entries = vault.entries + testEntry("Lost", folder = UUID.randomUUID())) }
    }

    @Test
    fun `folders cannot contain each other`() {
        val a = testFolder("A", parent = null)
        val b = testFolder("B", parent = a.id)
        assertInvalid { vault.copy(folders = vault.folders + a.copy(parent = b.id) + b) }
        assertInvalid { vault.copy(folders = vault.folders + a.copy(parent = a.id)) }
    }

    @Test
    fun `every folder and entry has its own ID`() {
        assertInvalid { vault.copy(folders = vault.folders + vault.folders.last()) }
        assertInvalid { vault.copy(entries = vault.entries + vault.entries.last()) }
    }

    @Test
    fun `the recycle bin has to be a folder below the top level`() {
        assertInvalid { vault.copy(recycleBin = RecycleBin(UUID.randomUUID(), now)) }
        assertInvalid { vault.copy(recycleBin = RecycleBin(vault.topLevel.id, now)) }
    }

    @Test
    fun `the text forms contain nothing from the vault`() {
        val entry = vault.entries.first()
        for (text in listOf(vault, entry, entry.content, vault.folders.last(), DecodeResult.Opened(vault)).map {
            "$it"
        }) {
            for (hidden in listOf("Example", "alice", "example.org", "Note", "Work")) assertFalse(hidden in text, text)
        }
    }

    private fun assertInvalid(block: () -> Vault) {
        assertFailsWith<IllegalArgumentException> { block() }
    }
}
