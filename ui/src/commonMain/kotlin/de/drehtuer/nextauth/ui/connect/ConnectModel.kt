package de.drehtuer.nextauth.ui.connect

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.PreviousConnection
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.Logins
import de.drehtuer.nextauth.domain.sync.SyncStatus
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.TypedProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Shows the login that is in progress, or begins one. The login itself does not belong to the screen, so that it goes
 * on after the app was locked.
 *
 * @property hasVault whether the phone has a vault, which is then uploaded or merged
 * @property status names what is connected in the end
 */
class ConnectModel(private val logins: Logins, val status: StateFlow<SyncStatus>, val hasVault: Boolean) :
    ScreenModel {
    private var login by mutableStateOf(logins.current ?: logins.begin())
    private val now: LoginState get() = state.value
    val state: StateFlow<LoginState> get() = login.controller.state

    /** The connection that is renewed, or null if there is none. */
    val previous: PreviousConnection? get() = login.previous

    /** The login pages to open in the browser. */
    val pages: Flow<String> get() = login.controller.pages
    val address = TextFieldState((now as? LoginState.EnteringUrl)?.input.orEmpty())
    val path = TextFieldState(
        (now as? LoginState.ChoosingPath)?.input ?: (previous?.path ?: RemotePath.DEFAULT).toString(),
    )
    val passphrase = TextFieldState()

    /** That the content of each field was tried. What was wrong with it is in the [state]. */
    val triedAddress = TypedProblem<Unit>(address)
    val triedPath = TypedProblem<Unit>(path)
    val triedPassphrase = TypedProblem<Unit>(passphrase)

    /** Whether the user has decided to open or merge the vault that was found. */
    var isEnteringPassphrase by mutableStateOf(false)
        private set

    /** Whether the user has confirmed that the passphrase of the phone's vault no longer works after merging. */
    var isUnderstood by mutableStateOf(false)

    fun confirmAddress() {
        dispatch(LoginEvent.UrlChanged(address.text.toString()))
        triedAddress.current = Unit
        dispatch(LoginEvent.UrlConfirmed)
    }

    fun confirmPath() {
        dispatch(LoginEvent.PathChanged(path.text.toString()))
        triedPath.current = Unit
        dispatch(LoginEvent.PathConfirmed)
    }

    /** Logs in once more at the [server], which has rejected the new access. */
    fun logInAgain(server: String) {
        login = logins.begin(LoginState.EnteringUrl(server))
        dispatch(LoginEvent.UrlConfirmed)
    }

    fun useExisting() {
        isEnteringPassphrase = true
    }

    fun confirmPassphrase() {
        if (passphrase.text.isEmpty()) return
        triedPassphrase.current = Unit
        dispatch(LoginEvent.PassphraseEntered(PassphraseHash.of(passphrase.text.toString())))
    }

    /** For what needs nothing of the fields. */
    fun dispatch(event: LoginEvent) = login.controller.dispatch(event)

    /** While something is stored, which decides on the next step. */
    override val isBusy: Boolean
        get() = when (val state = now) {
            is LoginState.CheckingPath -> true
            is LoginState.ExistingVault -> state.isBusy
            is LoginState.Polling -> state.renewed != null
            else -> false
        }

    override val hasStepBack: Boolean get() = isEnteringPassphrase && now is LoginState.ExistingVault

    override fun stepBack() {
        isEnteringPassphrase = false
    }

    /** What was typed goes to the login, which stays if the app is locked. The passphrase does not. */
    override fun left() {
        passphrase.clearText()
        val state = now
        val typedAddress = address.text.toString()
        val typedPath = path.text.toString()
        if (state is LoginState.EnteringUrl && typedAddress != state.input) {
            dispatch(LoginEvent.UrlChanged(typedAddress))
        }
        if (state is LoginState.ChoosingPath && typedPath != state.input) dispatch(LoginEvent.PathChanged(typedPath))
    }
}
