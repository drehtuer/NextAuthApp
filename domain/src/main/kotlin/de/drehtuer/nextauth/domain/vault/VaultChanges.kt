package de.drehtuer.nextauth.domain.vault

import kotlin.time.Instant

/**
 * How many entries and folders were added, changed, moved or deleted after [time]. Those of the same second are not
 * counted, because KeePass stores no parts of it.
 */
fun Vault.changesSince(time: Instant): Int {
    val changedEntries = entries.count { it.content.modified > time || it.moved > time || it.created > time }
    // The recycle bin is created by the app itself.
    val changedFolders = folders.count {
        it.id != recycleBin?.folder && (it.modified > time || it.moved > time || it.created > time)
    }
    return changedEntries + changedFolders + deletions.count { it.time > time }
}
