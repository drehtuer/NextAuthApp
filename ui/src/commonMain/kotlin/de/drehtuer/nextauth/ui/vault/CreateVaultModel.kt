package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.domain.vault.checkNewPassphrase
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CreateVaultModel(private val lock: LockController, private val scope: CoroutineScope) : ScreenModel {
    val passphrase = TextFieldState()
    val repetition = TextFieldState()
    var isStoredElsewhere by mutableStateOf(false)
        private set
    val passphraseProblem = TypedProblem<PassphraseProblem>(passphrase, repetition)

    /** Whether the user wanted to go on without confirming that the passphrase is stored elsewhere. */
    var isConfirmationMissing by mutableStateOf(false)
        private set

    /** Why the vault was not created. */
    var problem by mutableStateOf<VaultProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun confirm(isStored: Boolean) {
        isStoredElsewhere = isStored
        isConfirmationMissing = false
    }

    fun create() {
        if (isBusy) return
        problem = null
        val entered = passphrase.text.toString()
        passphraseProblem.current = checkNewPassphrase(entered, repetition.text.toString())
        isConfirmationMissing = !isStoredElsewhere
        if (passphraseProblem.current != null || isConfirmationMissing) return
        isBusy = true
        scope.launch {
            problem = lock.create(entered).toProblem()
            isBusy = false
        }
    }
}
