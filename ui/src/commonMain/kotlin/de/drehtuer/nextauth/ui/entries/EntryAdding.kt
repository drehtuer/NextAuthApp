package de.drehtuer.nextauth.ui.entries

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.NewEntry
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.entriesWithKey
import de.drehtuer.nextauth.domain.vault.withEntry
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Adds one entry to the vault, however the user has entered it. If its key is already there, the user is asked first.
 *
 * @property folder the one for the entry unless another is chosen, or null for the top level
 * @param onAdded is called with the ID of the new entry after it was saved
 */
class EntryAdding(
    private val session: VaultSession,
    private val now: () -> Instant,
    private val scope: CoroutineScope,
    val folder: UUID?,
    private val onAdded: (UUID) -> Unit,
) {
    /** The entry to add, and its folder, or null for the top level. */
    private var pending: Pair<NewEntry, UUID?>? = null

    /** The entry with the same key, while the user is asked whether to add another one. */
    var duplicate by mutableStateOf<VaultEntry?>(null)
        private set

    /** Why the entry was not saved. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set

    fun add(entry: NewEntry, folder: UUID? = this.folder) {
        if (isBusy) return
        pending = entry to folder
        failure = null
        duplicate = session.vault.value?.entriesWithKey(entry.account.parameters.key)?.firstOrNull()
        if (duplicate == null) save()
    }

    /** Saves the last entry, although there is one with the same key, or again after a failure. */
    fun save() {
        val (entry, folder) = pending ?: return
        if (isBusy) return
        val id = UUID.randomUUID()
        duplicate = null
        failure = null
        isBusy = true
        scope.launch {
            val result = session.change { it.withEntry(entry, id, folder ?: it.topLevel.id, now()) }
            isBusy = false
            if (result == ChangeResult.SAVED) onAdded(id) else failure = result
        }
    }

    /** Forgets the last entry. */
    fun cancel() {
        pending = null
        duplicate = null
        failure = null
    }
}
