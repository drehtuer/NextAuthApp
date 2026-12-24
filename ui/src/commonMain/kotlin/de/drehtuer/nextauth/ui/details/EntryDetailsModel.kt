package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.domain.vault.EntryTexts
import de.drehtuer.nextauth.domain.vault.FolderChoice
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.domain.vault.withEditedEntry
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.lock.UnlockAgainModel
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the user has typed to change [entry]. The [folder] is null for the top level. */
class EntryEditing(entry: VaultEntry, vault: Vault) {
    private val before = EntryTexts(entry.content)
    private val folderBefore = entry.folder.takeIf { it != vault.topLevel.id }
    val provider = TextFieldState(before.provider)
    val account = TextFieldState(before.account)
    val link = TextFieldState(before.link)
    val note = TextFieldState(before.note)
    val folders: List<FolderChoice> = vault.folderChoices()
    var folder by mutableStateOf(folderBefore)
    var problems by mutableStateOf<Set<EntryProblem>>(emptySet())
        private set

    val texts
        get() = EntryTexts(
            provider.text.toString(),
            account.text.toString(),
            link.text.toString(),
            note.text.toString(),
        )
    val hasChanges: Boolean get() = texts != before || folder != folderBefore

    /** Whether the input can be saved. Otherwise the [problems] say why not. */
    fun check(): Boolean {
        problems = texts.problems(before)
        return problems.isEmpty()
    }
}

/** Shows the entry with the ID [id], and changes it. */
class EntryDetailsModel(
    private val session: VaultSession,
    val id: UUID,
    private val unlockAgain: UnlockAgain,
    val qrCodes: QrCodes,
    private val now: () -> Instant,
    private val scope: CoroutineScope,
) : ScreenModel {
    val vault: StateFlow<Vault?> get() = session.vault

    /** What the user has typed, or null if the entry is only shown. */
    var editing by mutableStateOf<EntryEditing?>(null)
        private set

    /** Whether the user is asked before the input is lost. */
    var isDiscarding by mutableStateOf(false)
        private set

    /** Why the last change was not saved. */
    var failure by mutableStateOf<ChangeResult?>(null)
        private set

    /** Asks the user to unlock again before the key is shown. */
    var asking by mutableStateOf<UnlockAgainModel?>(null)
        private set
    var isKeyVisible by mutableStateOf(false)
        private set
    override var isBusy by mutableStateOf(false)
        private set

    override val hasStepBack: Boolean get() = editing != null || isKeyVisible

    override fun stepBack() {
        if (editing?.hasChanges == true) isDiscarding = true else discard()
        isKeyVisible = false
    }

    fun edit() {
        val vault = vault.value ?: return
        editing = vault.entries.find { it.id == id }?.let { EntryEditing(it, vault) }
        isKeyVisible = false
    }

    fun discard() {
        editing = null
        isDiscarding = false
        failure = null
    }

    fun keep() {
        isDiscarding = false
    }

    fun save() {
        val editing = editing
        if (isBusy || editing == null || !editing.check()) return
        change { it.withEditedEntry(id, editing.texts, editing.folder ?: it.topLevel.id, now()) }
    }

    fun askForKey() {
        asking = UnlockAgainModel(unlockAgain, scope) {
            // The user can have cancelled or left while the input was checked.
            if (asking != null) isKeyVisible = true
            asking = null
        }
    }

    fun cancelAsking() {
        asking = null
    }

    override fun left() {
        isKeyVisible = false
    }

    private fun change(edit: (Vault) -> Vault) {
        isBusy = true
        failure = null
        scope.launch {
            val result = session.change(edit)
            isBusy = false
            if (result == ChangeResult.SAVED) discard() else failure = result
        }
    }
}
