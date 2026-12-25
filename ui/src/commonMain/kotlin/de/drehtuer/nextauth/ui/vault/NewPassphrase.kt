package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.domain.vault.checkNewPassphrase
import de.drehtuer.nextauth.ui.common.TypedProblem

/** What the user enters to choose a passphrase. */
class NewPassphrase {
    val passphrase = TextFieldState()
    val repetition = TextFieldState()
    var isStoredElsewhere by mutableStateOf(false)
        private set
    val problem = TypedProblem<PassphraseProblem>(passphrase, repetition)

    /** Whether the user wanted to go on without confirming that the passphrase is stored elsewhere. */
    var isConfirmationMissing by mutableStateOf(false)
        private set

    val isEntered: Boolean get() = passphrase.text.isNotEmpty() && repetition.text.isNotEmpty()

    fun confirm(isStored: Boolean) {
        isStoredElsewhere = isStored
        isConfirmationMissing = false
    }

    /** The passphrase if it can be used. Otherwise it is null, and the user sees what is missing. */
    fun accepted(): String? {
        val entered = passphrase.text.toString()
        problem.current = checkNewPassphrase(entered, repetition.text.toString())
        isConfirmationMissing = !isStoredElsewhere
        return entered.takeIf { problem.current == null && isStoredElsewhere }
    }
}
