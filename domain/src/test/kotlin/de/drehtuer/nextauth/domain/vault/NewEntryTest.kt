package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import org.junit.jupiter.api.Test

class NewEntryTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val mail = testFolder("mail", work.id)
    private val bin = testFolder("Recycle bin", top.id)
    private val old = testFolder("Old", bin.id)
    private val vault =
        Vault(listOf(old, mail, bin, top, work), recycleBin = RecycleBin(bin.id, TEST_TIME))
    private val key = OtpKey("a made-up key".encodeToByteArray())
    private val new = NewEntry(OtpAccount("GitHub", "alice", OtpParameters(key)), "https://github.com")
    private val id = UUID.randomUUID()

    @Test
    fun `a new entry is in its folder, with times in whole seconds`() {
        val added = vault.withEntry(new, id, work.id, TEST_TIME + 700.milliseconds).entries.single()
        val content =
            EntryContent("GitHub", "alice", "https://github.com", parameters = OtpParameters(key), modified = TEST_TIME)
        assertEquals(VaultEntry(id, work.id, content, created = TEST_TIME, moved = TEST_TIME), added)
        assertEquals(TEST_TIME, Vault.empty(id, TEST_TIME + 700.milliseconds).topLevel.modified)
    }

    @Test
    fun `adds several entries at once, each with an ID of its own`() {
        val other = NewEntry(OtpAccount("Other", "bob", OtpParameters(key)))
        val entries = vault.withEntries(listOf(new, other), work.id, TEST_TIME).entries
        assertEquals(listOf("GitHub", "Other"), entries.map { it.content.provider })
        assertEquals(setOf(work.id), entries.map { it.folder }.toSet())
        assertEquals(2, entries.map { it.id }.toSet().size)
        assertEquals(vault, vault.withEntries(emptyList(), work.id, TEST_TIME))
    }

    @Test
    fun `an entry whose folder is gone comes to the top level`() {
        assertEquals(top.id, vault.withEntry(new, id, UUID.randomUUID(), TEST_TIME).entries.single().folder)
    }

    @Test
    fun `finds the entries with the same key, but not in the recycle bin`() {
        val entries = listOf(
            testEntry("Same", work.id),
            testEntry("Deleted", bin.id),
            testEntry("No code", top.id).run { copy(content = content.copy(parameters = null)) },
        )
        val vault = vault.copy(entries = entries)
        assertEquals(listOf("Same"), vault.entriesWithKey(key).map { it.content.provider })
        assertEquals(emptyList(), vault.entriesWithKey(OtpKey(byteArrayOf(1))))
    }

    @Test
    fun `an entry can be put into every folder outside the recycle bin`() {
        val expected = listOf(FolderChoice(work.id, listOf("Work")), FolderChoice(mail.id, listOf("Work", "mail")))
        assertEquals(expected, vault.folderChoices())
        assertEquals("FolderChoice(${work.id})", expected.first().toString())
    }
}
