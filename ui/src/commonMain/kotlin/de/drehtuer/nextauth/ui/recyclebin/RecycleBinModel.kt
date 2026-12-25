package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.RecycledItem
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.withEmptyRecycleBin
import de.drehtuer.nextauth.domain.vault.withRestoredEntry
import de.drehtuer.nextauth.domain.vault.withRestoredFolder
import de.drehtuer.nextauth.domain.vault.withoutRecycledEntry
import de.drehtuer.nextauth.domain.vault.withoutRecycledFolder
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.VaultChange
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** What the user is asked before it is deleted permanently. */
sealed interface PermanentDeletion {
    data class One(val item: RecycledItem) : PermanentDeletion

    data object All : PermanentDeletion
}

class RecycleBinModel(private val session: VaultSession, val now: () -> Instant, scope: CoroutineScope) : ScreenModel {
    val vault: StateFlow<Vault?> get() = session.vault
    val change = VaultChange(session, scope)
    var question by mutableStateOf<PermanentDeletion?>(null)
        private set
    override val isBusy: Boolean get() = change.isBusy

    fun restore(item: RecycledItem) = change.save { vault ->
        when (item) {
            is RecycledItem.Entry -> vault.withRestoredEntry(item.entry.id, now())
            is RecycledItem.Folder -> vault.withRestoredFolder(item.folder.id, now())
        }
    }

    fun ask(deletion: PermanentDeletion) {
        question = deletion
    }

    fun cancel() {
        question = null
    }

    fun delete() {
        val deletion = question ?: return
        question = null
        change.save { vault ->
            when (deletion) {
                is PermanentDeletion.One -> vault.without(deletion.item)
                PermanentDeletion.All -> vault.withEmptyRecycleBin(now())
            }
        }
    }

    private fun Vault.without(item: RecycledItem) = when (item) {
        is RecycledItem.Entry -> withoutRecycledEntry(item.entry.id, now())
        is RecycledItem.Folder -> withoutRecycledFolder(item.folder.id, now())
    }
}
