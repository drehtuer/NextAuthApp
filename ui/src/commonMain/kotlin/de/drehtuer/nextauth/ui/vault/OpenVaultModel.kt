package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class OpenVaultModel(
    private val file: PickedFile,
    private val lock: LockController,
    private val scope: CoroutineScope,
) : ScreenModel {
    val fileName: String get() = file.name
    val passphrase = TextFieldState()

    /** Set if the file does not open with the passphrase. */
    val passphraseProblem = TypedProblem<VaultProblem>(passphrase)

    /** Any other reason why there is no vault. */
    var problem by mutableStateOf<VaultProblem?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    fun open() {
        if (isBusy) return
        problem = null
        isBusy = true
        val entered = passphrase.text.toString()
        scope.launch {
            val content = file.read()
            val found = when (content) {
                null -> VaultProblem.FileNotReadable
                else -> lock.openFile(content, entered).toProblem()
            }
            val isPassphraseWrong = found == VaultProblem.NotOpened(DecodeProblem.WRONG_PASSPHRASE)
            passphraseProblem.current = found.takeIf { isPassphraseWrong }
            problem = found.takeUnless { isPassphraseWrong }
            isBusy = false
        }
    }

    /** Whoever opens the app next must not find what was typed. */
    override fun left() = passphrase.clearText()
}
