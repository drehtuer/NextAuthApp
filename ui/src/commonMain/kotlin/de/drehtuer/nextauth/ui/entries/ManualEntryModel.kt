package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryInput
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.domain.vault.FolderChoice
import de.drehtuer.nextauth.domain.vault.NewEntry
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.entriesWithKey
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.domain.vault.withEntry
import de.drehtuer.nextauth.ui.ScreenModel
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the user is asked before the screen goes on. */
sealed interface EntryQuestion {
    /** @property existing an entry with the same key */
    data class Duplicate(val existing: VaultEntry) : EntryQuestion

    data object Discard : EntryQuestion
}

/**
 * Typing in an entry.
 *
 * @param onAdded is called with the ID of the new entry after it was saved
 * @param onDiscarded is called when the user gives up what was typed
 */
class ManualEntryModel(
    private val session: VaultSession,
    private val now: () -> Instant,
    private val scope: CoroutineScope,
    private val onAdded: (UUID) -> Unit,
    private val onDiscarded: () -> Unit,
) : ScreenModel {
    val provider = TextFieldState()
    val account = TextFieldState()
    val key = TextFieldState()
    val link = TextFieldState()
    val period = TextFieldState(OtpParameters.DEFAULT_PERIOD.toString())
    var algorithm by mutableStateOf(OtpAlgorithm.SHA1)
    var digits by mutableStateOf(OtpParameters.DEFAULT_DIGITS)

    /** The folders to choose from, without the top level. */
    val folders: List<FolderChoice> = session.vault.value?.folderChoices().orEmpty()

    /** The chosen folder, or null for the top level. */
    var folder by mutableStateOf<UUID?>(null)

    var problems by mutableStateOf<Set<EntryProblem>>(emptySet())
        private set
    var question by mutableStateOf<EntryQuestion?>(null)
        private set

    /** Why the entry was not saved. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set
    override var isBusy by mutableStateOf(false)
        private set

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
        question = EntryQuestion.Discard
    }

    fun discard() = onDiscarded()

    fun dismissQuestion() {
        question = null
    }

    /** Adds the entry, unless its key is already in the vault. Then the user is asked. */
    fun add() {
        if (isBusy) return
        val input = input
        problems = input.problems
        failure = null
        val entry = input.read() ?: return
        val existing = session.vault.value?.entriesWithKey(entry.account.parameters.key).orEmpty().firstOrNull()
        if (existing == null) save(entry) else question = EntryQuestion.Duplicate(existing)
    }

    /** Adds the entry although there is one with the same key. */
    fun addAnyway() {
        question = null
        if (!isBusy) input.read()?.let(::save)
    }

    private fun save(entry: NewEntry) {
        val id = UUID.randomUUID()
        isBusy = true
        scope.launch {
            val result = session.change { it.withEntry(entry, id, folder ?: it.topLevel.id, now()) }
            isBusy = false
            if (result == ChangeResult.SAVED) onAdded(id) else failure = result
        }
    }
}
