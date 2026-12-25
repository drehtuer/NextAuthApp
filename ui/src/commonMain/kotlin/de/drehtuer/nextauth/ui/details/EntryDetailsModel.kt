package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import de.drehtuer.nextauth.domain.vault.withFavourite
import de.drehtuer.nextauth.domain.vault.withRecycledEntry
import de.drehtuer.nextauth.ui.AppServices
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import de.drehtuer.nextauth.ui.lock.UnlockAgainModel
import java.util.UUID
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

    /** What is wrong with each field. */
    val nameProblem = TypedProblem<EntryProblem>(provider, account)
    val linkProblem = TypedProblem<EntryProblem>(link)

    val texts
        get() = EntryTexts(
            provider.text.toString(),
            account.text.toString(),
            link.text.toString(),
            note.text.toString(),
        )
    val hasChanges: Boolean get() = texts != before || folder != folderBefore

    /** Whether the input can be saved. Otherwise the fields say why not. */
    fun check(): Boolean {
        val problems = texts.problems(before)
        nameProblem.current = EntryProblem.NO_NAME.takeIf { it in problems }
        linkProblem.current = EntryProblem.INVALID_LINK.takeIf { it in problems }
        return problems.isEmpty()
    }
}

/**
 * Shows the entry with the ID [id], and changes it.
 *
 * @param onDeleted is called after the entry was moved to the recycle bin
 */
class EntryDetailsModel(
    private val session: VaultSession,
    val id: UUID,
    private val services: AppServices,
    private val scope: CoroutineScope,
    private val onDeleted: () -> Unit,
) : ScreenModel {
    val vault: StateFlow<Vault?> get() = session.vault
    val qrCodes: QrCodes get() = services.qrCodes

    /** What the user has typed, or null if the entry is only shown. */
    var editing by mutableStateOf<EntryEditing?>(null)
        private set

    /** Whether the user is asked before the input is lost. */
    var isDiscarding by mutableStateOf(false)
        private set

    /** Whether the user is asked before the entry is deleted. */
    var isDeleting by mutableStateOf(false)

    private var retry: () -> Unit = {}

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
        change(::discard) { it.withEditedEntry(id, editing.texts, editing.folder ?: it.topLevel.id, services.now()) }
    }

    /** Moves the entry to the recycle bin, after the user was asked. */
    fun delete() {
        isDeleting = false
        if (!isBusy) change(onDeleted) { it.withRecycledEntry(id, newBin = UUID.randomUUID(), services.now()) }
    }

    /** Marks the entry as a favourite, or removes the mark. */
    fun setFavourite(isFavourite: Boolean) {
        if (!isBusy) change({}) { it.withFavourite(id, isFavourite, services.now()) }
    }

    /** Repeats the change that was not saved. */
    fun tryAgain() {
        if (!isBusy) retry()
    }

    fun askForKey() {
        asking = UnlockAgainModel(services.unlockAgain, scope) {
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

    private fun change(onSaved: () -> Unit, edit: (Vault) -> Vault) {
        isBusy = true
        failure = null
        retry = { change(onSaved, edit) }
        scope.launch {
            val result = session.change(edit)
            isBusy = false
            if (result == ChangeResult.SAVED) onSaved() else failure = result
        }
    }
}
