package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.junit.jupiter.api.Test

class EntryEditTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val entry = testEntry("Example", top.id)
    private val other = testEntry("Other", top.id)
    private val vault = Vault(listOf(top, work), listOf(entry, other))
    private val texts = EntryTexts(entry.content)
    private val later = TEST_TIME + 1.days

    private fun edit(texts: EntryTexts, folder: UUID = top.id, now: Instant = later) =
        vault.withEditedEntry(entry.id, texts, folder, now).entries.first()

    @Test
    fun `an edit keeps the code and puts the version before into the history`() {
        val edited = edit(
            EntryTexts(" Example Shop ", "bob", " https://example.org ", " a note "),
            now =
            later + 5.milliseconds,
        )
        val content = entry.content.copy(
            provider = "Example Shop",
            account = "bob",
            link = "https://example.org",
            note = " a note ",
            modified = later,
        )
        assertEquals(entry.copy(content = content, history = listOf(entry.content)), edited)
        assertEquals(entry.content.parameters, edited.content.parameters)
        assertEquals(other, vault.withEditedEntry(entry.id, texts, work.id, later).entries.last())
    }

    @Test
    fun `putting it into another folder is a move without a new version`() {
        assertEquals(
            entry.copy(folder = work.id, moved = later, previousFolder = top.id),
            edit(texts, work.id),
        )
    }

    @Test
    fun `nothing changes without a difference, or if the entry or folder is gone`() {
        assertEquals(vault, vault.withEditedEntry(entry.id, texts, top.id, later))
        assertEquals(vault, vault.withEditedEntry(UUID.randomUUID(), texts, work.id, later))
        assertEquals(entry, edit(texts, folder = UUID.randomUUID()))
    }

    @Test
    fun `an edit is later than the last change, even if the clock is behind`() {
        val changed = texts.copy(note = "new")
        assertEquals(TEST_TIME + 1.seconds, edit(changed, now = TEST_TIME - 1.days).content.modified)
        val moved = vault.copy(entries = listOf(entry.copy(moved = later)))
        val edited = moved.withEditedEntry(entry.id, changed, top.id, TEST_TIME).entries.single()
        assertEquals(later + 1.seconds, edited.content.modified)
    }

    @Test
    fun `names the problems of the texts`() {
        assertEquals(emptySet(), texts.copy(provider = "").problems(texts))
        assertEquals(setOf(EntryProblem.NO_NAME), texts.copy(provider = " ", account = "").problems(texts))
        assertEquals(setOf(EntryProblem.INVALID_LINK), texts.copy(link = "javascript:alert(1)").problems(texts))
        assertEquals(emptySet(), texts.copy(link = " https://example.org ").problems(texts))
    }

    @Test
    fun `a link of another app is no problem as long as it stays, and can be removed`() {
        val before = texts.copy(link = "example.org")
        assertEquals(emptySet(), before.copy(note = "new").problems(before))
        assertEquals(emptySet(), before.copy(link = "").problems(before))
        assertEquals(setOf(EntryProblem.INVALID_LINK), before.copy(link = "example.com").problems(before))
    }

    @Test
    fun `marking and unmarking a favourite keeps everything else, and is a new version`() {
        val marked = vault.withFavourite(entry.id, isFavourite = true, later)
        val content = entry.content.copy(favourite = true, modified = later)
        assertEquals(entry.copy(content = content, history = listOf(entry.content)), marked.entries.first())
        assertEquals(other, marked.entries.last())
        val unmarked = marked.withFavourite(entry.id, isFavourite = false, later).entries.first()
        assertEquals(entry.content.copy(modified = later + 1.seconds), unmarked.content)
        assertEquals(marked, marked.withFavourite(entry.id, isFavourite = true, later))
    }

    @Test
    fun `a favourite reaches the other phone`() {
        val marked = vault.withFavourite(entry.id, isFavourite = true, later)
        assertEquals(listOf(entry.id), merge(server = marked, phone = vault).favourites().map { it.id })
        val unmarked = marked.withFavourite(entry.id, isFavourite = false, later)
        assertEquals(emptyList(), merge(server = marked, phone = unmarked).favourites())
    }

    @Test
    fun `the text form contains nothing of the entry`() {
        assertEquals("EntryTexts(hidden)", texts.toString())
    }
}
