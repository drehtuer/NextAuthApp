package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.withEmptyRecycleBin
import de.drehtuer.nextauth.domain.vault.withRestoredEntry
import de.drehtuer.nextauth.domain.vault.withoutRecycledEntry
import de.drehtuer.nextauth.ui.ScreenModel
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the user is asked before it is deleted permanently. */
sealed interface PermanentDeletion {
    data class One(val entry: VaultEntry) : PermanentDeletion

    data object All : PermanentDeletion
}

class RecycleBinModel(private val session: VaultSession, val now: () -> Instant, private val scope: CoroutineScope) :
    ScreenModel {
    val vault: StateFlow<Vault?> get() = session.vault
    var question by mutableStateOf<PermanentDeletion?>(null)
        private set

    private var lastEdit: ((Vault) -> Vault)? = null

    /** Why the last change was not saved. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun restore(entry: VaultEntry) = change { it.withRestoredEntry(entry.id, now()) }

    fun ask(deletion: PermanentDeletion) {
        question = deletion
    }

    fun cancel() {
        question = null
    }

    fun delete() {
        val deletion = question ?: return
        question = null
        change { vault ->
            when (deletion) {
                is PermanentDeletion.One -> vault.withoutRecycledEntry(deletion.entry.id, now())
                PermanentDeletion.All -> vault.withEmptyRecycleBin(now())
            }
        }
    }

    /** Repeats the change that was not saved. */
    fun tryAgain() {
        lastEdit?.let(::change)
    }

    private fun change(edit: (Vault) -> Vault) {
        if (isBusy) return
        lastEdit = edit
        isBusy = true
        failure = null
        scope.launch {
            val result = session.change(edit)
            isBusy = false
            failure = result.takeIf { it != ChangeResult.SAVED }
        }
    }
}
