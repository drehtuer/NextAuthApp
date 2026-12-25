package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Gives the entry [id] the new [texts] and puts it into [folder]. The version before goes to its history. Nothing
 * changes if there is no such entry any more, or if it already is like this.
 */
fun Vault.withEditedEntry(id: UUID, texts: EntryTexts, folder: UUID, now: Instant): Vault = changeEntry(id) { entry ->
    val time = timeAfter(now, entry)
    val new = texts.trimmed()
    val edited = if (new == EntryTexts(entry.content)) {
        entry
    } else {
        entry.copy(
            content = entry.content.copy(
                provider = new.provider,
                account = new.account,
                link = new.link,
                note = new.note,
                modified = time,
            ),
            history = entry.history + entry.content,
        )
    }
    if (folder == entry.folder || folders.none { it.id == folder }) edited else edited.movedTo(folder, time)
}

/** Marks the entry [id] as a favourite, or removes the mark. The version before goes to its history. */
fun Vault.withFavourite(id: UUID, isFavourite: Boolean, now: Instant): Vault = changeEntry(id) { entry ->
    if (entry.content.favourite == isFavourite) {
        entry
    } else {
        entry.copy(
            content = entry.content.copy(favourite = isFavourite, modified = timeAfter(now, entry)),
            history = entry.history + entry.content,
        )
    }
}

internal fun Vault.changeEntry(id: UUID, change: (VaultEntry) -> VaultEntry): Vault =
    copy(entries = entries.map { if (it.id == id) change(it) else it })

internal fun VaultEntry.movedTo(folder: UUID, time: Instant) =
    copy(folder = folder, moved = time, previousFolder = this.folder)

/** The time of a change to [entry], which is later than the one before even if the clock is behind. */
internal fun timeAfter(now: Instant, entry: VaultEntry): Instant =
    maxOf(now.inWholeSeconds(), maxOf(entry.content.modified, entry.moved) + 1.seconds)
