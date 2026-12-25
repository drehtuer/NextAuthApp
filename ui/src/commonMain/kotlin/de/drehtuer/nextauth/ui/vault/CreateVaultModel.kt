package de.drehtuer.nextauth.ui.vault

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.ui.ScreenModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CreateVaultModel(private val lock: LockController, private val scope: CoroutineScope) : ScreenModel {
    val new = NewPassphrase()

    /** Why the vault was not created. */
    var problem by mutableStateOf<VaultProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun create() {
        if (isBusy) return
        problem = null
        val passphrase = new.accepted() ?: return
        isBusy = true
        scope.launch {
            problem = lock.create(passphrase).toProblem()
            isBusy = false
        }
    }
}
