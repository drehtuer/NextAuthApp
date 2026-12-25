package de.drehtuer.nextauth.ui.google

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.google.ExportedEntry
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.vault.FolderChoice
import de.drehtuer.nextauth.domain.vault.NewEntry
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.entriesWithKey
import de.drehtuer.nextauth.domain.vault.folderChoices
import java.util.UUID

/**
 * An entry that can be imported.
 *
 * @property isKnown whether the vault has an entry with the same key
 */
class ImportItem(val account: OtpAccount, val isKnown: Boolean) {
    /** Those that the vault already has are only imported if the user wants it. */
    var isSelected by mutableStateOf(!isKnown)
}

/** The [entries] of an export, of which the user chooses those for the [vault]. */
class ImportReview(entries: List<ExportedEntry>, vault: Vault?, folder: UUID?) {
    val usable: List<ImportItem> = entries.filterIsInstance<ExportedEntry.Usable>().map {
        ImportItem(it.account, isKnown = vault?.entriesWithKey(it.account.parameters.key).orEmpty().isNotEmpty())
    }
    val unusable: List<ExportedEntry.Unusable> = entries.filterIsInstance<ExportedEntry.Unusable>()

    /** The folders to choose from, without the top level. */
    val folders: List<FolderChoice> = vault?.folderChoices().orEmpty()

    /** The chosen folder, or null for the top level. */
    var folder by mutableStateOf(folder)

    val chosen: List<NewEntry> get() = usable.filter { it.isSelected }.map { NewEntry(it.account) }
}
