package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.vault.checkNewPassphrase
import de.drehtuer.nextauth.ui.ScreenModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CreateVaultModel(private val lock: LockController, private val scope: CoroutineScope) : ScreenModel {
    val passphrase = TextFieldState()
    val repetition = TextFieldState()
    var isStoredElsewhere by mutableStateOf(false)

    var problem by mutableStateOf<VaultProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun create() {
        if (isBusy) return
        val entered = passphrase.text.toString()
        problem = checkNewPassphrase(entered, repetition.text.toString())?.let(VaultProblem::Passphrase)
            ?: VaultProblem.NotConfirmed.takeUnless { isStoredElsewhere }
        if (problem != null) return
        isBusy = true
        scope.launch {
            problem = lock.create(entered).toProblem()
            isBusy = false
        }
    }
}
