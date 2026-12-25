package de.drehtuer.nextauth.ui.sync

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.sync.SyncController
import de.drehtuer.nextauth.domain.sync.SyncStatus
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.ui.AppServices
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow

/** How the synchronisation goes, and the sheet that tells it. */
class SyncModel(services: AppServices) {
    private val sync: SyncController = services.sync
    val status: StateFlow<SyncStatus> = services.connection.status
    val now: () -> Instant = services.now

    /** Whether the sheet is open. */
    var isOpen by mutableStateOf(false)
        private set

    /** The passphrase that was changed on another device. */
    val passphrase = TextFieldState()

    /** That the passphrase was tried. Whether it was wrong is in the [status]. */
    val triedPassphrase = TypedProblem<Unit>(passphrase)

    fun open() {
        isOpen = true
    }

    fun close() {
        isOpen = false
        passphrase.clearText()
    }

    /** The user has left the app. */
    fun left() = passphrase.clearText()

    fun synchronise() = sync.synchronise()

    fun uploadAgain() = sync.uploadAgain()

    fun enterPassphrase() {
        if (passphrase.text.isEmpty()) return
        triedPassphrase.current = Unit
        sync.enterPassphrase(PassphraseHash.of(passphrase.text.toString()))
    }
}
