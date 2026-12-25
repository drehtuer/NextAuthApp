package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.EntryInput
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.domain.vault.FolderChoice
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import java.util.UUID

/**
 * Typing in an entry.
 *
 * @property folders the folders to choose from, without the top level
 * @param onDiscarded is called when the user gives up what was typed
 */
class ManualEntryModel(val adding: EntryAdding, val folders: List<FolderChoice>, private val onDiscarded: () -> Unit) :
    ScreenModel {
    val provider = TextFieldState()
    val account = TextFieldState()
    val key = TextFieldState()
    val link = TextFieldState()
    val period = TextFieldState(OtpParameters.DEFAULT_PERIOD.toString())
    var algorithm by mutableStateOf(OtpAlgorithm.SHA1)
    var digits by mutableStateOf(OtpParameters.DEFAULT_DIGITS)

    /** The chosen folder, or null for the top level. */
    var folder by mutableStateOf<UUID?>(null)

    /** What is wrong with each field. */
    val nameProblem = TypedProblem<EntryProblem>(provider, account)
    val keyProblem = TypedProblem<EntryProblem>(key)
    val linkProblem = TypedProblem<EntryProblem>(link)
    val periodProblem = TypedProblem<EntryProblem>(period)

    /** Whether the settings are visible that are rarely needed. */
    var isAdvanced by mutableStateOf(false)

    /** Whether the user is asked before the input is lost. */
    var isDiscarding by mutableStateOf(false)
        private set
    override val isBusy: Boolean get() = adding.isBusy

    private val input
        get() = EntryInput(
            provider.text.toString(),
            account.text.toString(),
            key.text.toString(),
            link.text.toString(),
            algorithm,
            digits,
            period.text.toString(),
        )

    /** Going back asks first if something would be lost. */
    override val hasStepBack: Boolean get() = listOf(provider, account, key, link).any { it.text.isNotEmpty() }

    override fun stepBack() {
        isDiscarding = true
    }

    fun discard() = onDiscarded()

    fun keep() {
        isDiscarding = false
    }

    fun add() {
        val input = input
        val problems = input.problems
        nameProblem.current = EntryProblem.NO_NAME.takeIf { it in problems }
        keyProblem.current = EntryProblem.INVALID_KEY.takeIf { it in problems }
        linkProblem.current = EntryProblem.INVALID_LINK.takeIf { it in problems }
        periodProblem.current = EntryProblem.INVALID_PERIOD.takeIf { it in problems }
        // A problem there must not stay hidden.
        if (periodProblem.current != null) isAdvanced = true
        input.read()?.let { adding.add(it, folder) }
    }
}
