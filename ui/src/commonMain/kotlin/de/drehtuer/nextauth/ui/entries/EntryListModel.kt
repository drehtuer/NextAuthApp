package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.otp.validityAt
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.usedFolder
import de.drehtuer.nextauth.ui.AppServices
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.VaultChange
import de.drehtuer.nextauth.ui.sync.SyncModel
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** The code of an entry at one moment. */
data class CurrentCode(val digits: String, val validity: CodeValidity) {
    override fun toString(): String = "CurrentCode(hidden, $validity)"
}

/**
 * One of the places at which an entry is in the list.
 *
 * @property isOnTop whether it is the one among the favourites, which are above everything else
 */
data class EntryPlace(val entry: UUID, val isOnTop: Boolean = false)

/**
 * @param position where the user was in the list before
 * @param added the entry that the user has just added, whose code is visible at once
 */
class EntryListModel(
    private val session: VaultSession,
    services: AppServices,
    scope: CoroutineScope,
    val position: ListPosition,
    added: UUID? = null,
) : ScreenModel {
    val vault: StateFlow<Vault?> get() = session.vault
    private val now = services.now
    val settings: StateFlow<Settings> = services.settings.current
    val sync = SyncModel(services)
    val sorting = SortModel(services.settings)
    val change = VaultChange(session, scope)
    val folders = FoldersModel(change, now, position)
    val selection = SelectionModel(change, now)

    /** The place where a code is visible. There is never more than one. */
    var revealed by mutableStateOf(added?.let { EntryPlace(it) })
        private set

    /** The time that the visible code belongs to. It only goes on with [tick]. */
    private var time by mutableStateOf(now())

    /** The code that was copied last, as long as its entry is revealed, and when. */
    private var copied by mutableStateOf<String?>(null)
    private var copiedAt = time

    /** The entry whose adding was not confirmed yet. */
    private var news = added

    /** Shows the code of [entry] at one place and hides the one before, or hides it if it is already visible there. */
    fun toggle(entry: VaultEntry, isOnTop: Boolean = false) {
        val place = EntryPlace(entry.id, isOnTop)
        revealed = place.takeUnless { it == revealed || entry.content.parameters == null }
        copied = null
        tick()
    }

    fun startSearch() {
        left()
        position.search = TextFieldState()
    }

    /** Begins to select entries with [entry]. */
    fun select(entry: VaultEntry) {
        left()
        selection.start(entry.id)
    }

    fun openFolder(folder: UUID) {
        left()
        position.folder = folder
    }

    override val isBusy: Boolean get() = change.isBusy

    override val hasStepBack: Boolean
        get() = selection.selected != null || position.search != null || position.folder != null

    /** Ends selecting or searching, or leads to the folder above. */
    override fun stepBack() {
        left()
        when {
            selection.selected != null -> selection.stop()
            position.search != null -> position.search = null
            else ->
                position.folder =
                    vault.value?.let { it.usedFolder(position.folderIn(it).parent)?.belowTopLevel(it) }
        }
    }

    private fun VaultFolder.belowTopLevel(vault: Vault): UUID? = id.takeIf { it != vault.topLevel.id }

    /** To be called again and again while a code is visible. */
    fun tick() {
        time = now()
    }

    /** Hides the code, and forgets a typed passphrase. */
    override fun left() {
        revealed = null
        copied = null
        sync.left()
    }

    /** The code of [entry] if it is revealed at this place. */
    fun codeOf(entry: VaultEntry, isOnTop: Boolean = false): CurrentCode? = entry.content.parameters
        ?.takeIf { EntryPlace(entry.id, isOnTop) == revealed }
        ?.let { CurrentCode(it.codeAt(time), it.validityAt(time)) }

    /** Remembers that the code was copied, and returns the digits. */
    fun copy(code: CurrentCode): String = code.digits.also {
        copied = it
        copiedAt = now()
    }

    /** Whether exactly this code was copied a moment ago. */
    fun isCopied(code: CurrentCode): Boolean = code.digits == copied && time - copiedAt < CONFIRMATION_TIME

    /** The entry that the user has just added, only the first time. */
    fun takeNews(): VaultEntry? {
        val id = news
        news = null
        return vault.value?.entries?.find { it.id == id }
    }

    private companion object {
        val CONFIRMATION_TIME = 2.seconds
    }
}
