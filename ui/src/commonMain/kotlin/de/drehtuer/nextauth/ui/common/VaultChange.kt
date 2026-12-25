package de.drehtuer.nextauth.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Saves the changes that a screen makes to the vault, one after the other. */
class VaultChange(private val session: VaultSession, private val scope: CoroutineScope) {
    private var last: () -> Unit = {}

    /** Why the last change was not saved. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set

    /** Saves [edit] and then calls [onSaved]. Nothing happens while another change is running. */
    fun save(onSaved: () -> Unit = {}, edit: (Vault) -> Vault) {
        if (isBusy) return
        last = { save(onSaved, edit) }
        failure = null
        isBusy = true
        scope.launch {
            val result = session.change(edit)
            isBusy = false
            if (result == ChangeResult.SAVED) onSaved() else failure = result
        }
    }

    /** Repeats the change that was not saved. */
    fun tryAgain() {
        if (failure != null) last()
    }

    /** Forgets the change that was not saved. */
    fun giveUp() {
        failure = null
    }
}
