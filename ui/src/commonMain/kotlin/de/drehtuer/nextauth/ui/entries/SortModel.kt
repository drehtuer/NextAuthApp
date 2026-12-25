package de.drehtuer.nextauth.ui.entries

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.FolderOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.ui.common.SettingsChange

/** The order of the list. A choice is saved at once. */
class SortModel(settings: AppSettings) {
    val saving = SettingsChange(settings)

    /** Whether the user is choosing the order. */
    var isOpen by mutableStateOf(false)

    fun change(order: SortOrder) = saving.save { it.copy(sortOrder = order) }

    fun close() {
        isOpen = false
        saving.giveUp()
    }
}

/** Dates begin with the newest and names with A. Between names, the direction stays the same. */
internal fun SortOrder.by(order: EntryOrder): SortOrder {
    val isDate = order == EntryOrder.ADDED
    val isDescending = if (isDate == (entries == EntryOrder.ADDED)) areEntriesDescending else isDate
    return copy(entries = order, areEntriesDescending = isDescending)
}

/** The same for folders. */
internal fun SortOrder.by(order: FolderOrder): SortOrder =
    if (order == folders) this else copy(folders = order, areFoldersDescending = order == FolderOrder.CREATED)
