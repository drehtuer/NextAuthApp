package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.PickedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class OpenVaultModel(
    private val file: PickedFile,
    private val lock: LockController,
    private val scope: CoroutineScope,
) : ScreenModel {
    val fileName: String get() = file.name
    val passphrase = TextFieldState()

    var problem by mutableStateOf<VaultProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun open() {
        if (isBusy) return
        problem = null
        isBusy = true
        scope.launch {
            val content = file.read()
            problem = when (content) {
                null -> VaultProblem.FileNotReadable
                else -> lock.openFile(content, passphrase.text.toString()).toProblem()
            }
            isBusy = false
        }
    }
}
