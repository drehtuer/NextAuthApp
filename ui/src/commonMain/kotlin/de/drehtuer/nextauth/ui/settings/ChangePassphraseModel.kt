package de.drehtuer.nextauth.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import de.drehtuer.nextauth.ui.vault.NewPassphrase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class ChangePassphraseModel(private val session: VaultSession, private val scope: CoroutineScope) : ScreenModel {
    val current = TextFieldState()
    val currentProblem = TypedProblem<String>(current)
    val new = NewPassphrase()

    /** Why the new passphrase was not saved, apart from a wrong current one. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set
    var isChanged by mutableStateOf(false)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    /** The new passphrase stays, because the user may just be storing it elsewhere. */
    override fun left() = current.clearText()

    fun change() {
        if (isBusy) return
        failure = null
        currentProblem.current = null
        val passphrase = new.accepted() ?: return
        isBusy = true
        scope.launch {
            val currentHash = PassphraseHash.of(current.text.toString())
            when (val result = session.changePassphrase(currentHash, PassphraseHash.of(passphrase))) {
                ChangeResult.SAVED -> finish()
                ChangeResult.WRONG_PASSPHRASE -> currentProblem.current = "This is not your current passphrase"
                ChangeResult.USED_BEFORE -> new.problem.current = PassphraseProblem.USED_BEFORE
                else -> failure = result
            }
            isBusy = false
        }
    }

    /** The passphrases are no longer needed. */
    private fun finish() {
        for (field in listOf(current, new.passphrase, new.repetition)) field.clearText()
        isChanged = true
    }
}
