package de.drehtuer.nextauth.domain.nextcloud

import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultSession
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Where the login is. See "Connecting" in docs/architecture.adoc. */
sealed interface LoginState {
    data class EnteringUrl(val input: String = "", val problem: LoginProblem? = null) : LoginState

    data class Initiating(val serverUrl: String) : LoginState

    /**
     * The login page is open in the browser. [notGranted] is set after a check that found no access, and [problem] if
     * the check itself failed.
     */
    data class WaitingForBrowser(
        val serverUrl: String,
        val start: LoginStart,
        val startedAt: Instant,
        val notGranted: Boolean = false,
        val problem: LoginProblem? = null,
    ) : LoginState

    /** The app asks for the result. [renewed] is set while the new app password of the same account is stored. */
    data class Polling(
        val serverUrl: String,
        val start: LoginStart,
        val startedAt: Instant,
        val renewed: NextcloudAccount? = null,
    ) : LoginState

    data class Expired(val serverUrl: String) : LoginState

    /**
     * Access was granted. Nothing is stored before [Done]. If the server uses another address than the user has
     * entered, [enteredServer] is that one.
     */
    data class ChoosingPath(
        val account: NextcloudAccount,
        val input: String = RemotePath.DEFAULT.toString(),
        val problem: ConnectProblem? = null,
        val enteredServer: String? = null,
    ) : LoginState

    /** [enteredServer] is kept for the way back to [ChoosingPath], as in [ExistingVault]. */
    data class CheckingPath(val account: NextcloudAccount, val path: RemotePath, val enteredServer: String? = null) :
        LoginState

    /** @property isBusy while the file is opened or merged */
    data class ExistingVault(
        val account: NextcloudAccount,
        val path: RemotePath,
        val found: FoundVault,
        val isBusy: Boolean = false,
        val problem: ConnectProblem? = null,
        val enteredServer: String? = null,
    ) : LoginState

    /** Connected. The vault is open in [openedVault] if the phone had none before. */
    data class Done(val openedVault: VaultSession? = null) : LoginState

    data object Cancelled : LoginState
}

sealed interface LoginEvent {
    data class UrlChanged(val input: String) : LoginEvent

    data object UrlConfirmed : LoginEvent

    data class StartFinished(val result: StartResult) : LoginEvent

    /** The app is in focus again and unlocked. */
    data object Returned : LoginEvent

    data object CheckRequested : LoginEvent

    data object PageRequested : LoginEvent

    data class PollFinished(val result: PollResult) : LoginEvent

    data object StartOver : LoginEvent

    data class PathChanged(val input: String) : LoginEvent

    data object PathConfirmed : LoginEvent

    /** Opens or merges the vault on the server with the hash of its passphrase. */
    data class PassphraseEntered(val hash: PassphraseHash) : LoginEvent

    data object OtherPath : LoginEvent

    data class ConnectFinished(val result: ConnectResult) : LoginEvent

    data object Cancel : LoginEvent
}

/** What has to happen after a transition. */
sealed interface LoginEffect {
    data class Start(val serverUrl: String) : LoginEffect

    data class OpenPage(val url: String) : LoginEffect {
        override fun toString(): String = "OpenPage(hidden)"
    }

    data class Poll(val start: LoginStart) : LoginEffect

    data class CheckPath(val account: NextcloudAccount, val path: RemotePath) : LoginEffect

    data class UseExisting(val account: NextcloudAccount, val path: RemotePath, val hash: PassphraseHash) : LoginEffect

    data class Renew(val account: NextcloudAccount) : LoginEffect

    /** Stops what is running, takes back what was stored, and revokes the app password. */
    data class Revoke(val account: NextcloudAccount, val removesVault: Boolean = false) : LoginEffect
}

data class LoginTransition(val state: LoginState, val effect: LoginEffect? = null)

/** The connection that the user renews by signing in again. */
data class PreviousConnection(val serverUrl: String, val loginName: String, val path: RemotePath) {
    override fun toString(): String = "PreviousConnection(serverUrl=$serverUrl)"
}

/**
 * Decides each step of the login. The clock [now] is only needed to notice that the login has expired. If the user
 * signs in again with the account of the [previous] connection, its path stays.
 */
class LoginStateMachine(private val previous: PreviousConnection? = null, private val now: () -> Instant) {
    /** The state after [event], and what to do. Events that do not fit the state are ignored. */
    fun transition(state: LoginState, event: LoginEvent): LoginTransition =
        (if (event == LoginEvent.Cancel) cancel(state) else step(state, event)) ?: LoginTransition(state)

    private fun cancel(state: LoginState): LoginTransition? = when (state) {
        LoginState.Cancelled, is LoginState.Done -> null
        is LoginState.Polling -> LoginTransition(LoginState.Cancelled, state.renewed?.let { LoginEffect.Revoke(it) })
        is LoginState.ChoosingPath -> LoginTransition(LoginState.Cancelled, LoginEffect.Revoke(state.account))
        is LoginState.CheckingPath -> LoginTransition(LoginState.Cancelled, LoginEffect.Revoke(state.account))
        is LoginState.ExistingVault -> LoginTransition(
            LoginState.Cancelled,
            LoginEffect.Revoke(state.account, removesVault = state.isBusy && state.found.isPhoneEmpty),
        )
        else -> LoginTransition(LoginState.Cancelled)
    }

    private fun step(state: LoginState, event: LoginEvent): LoginTransition? = when (state) {
        is LoginState.EnteringUrl -> enteringUrl(state, event)
        is LoginState.Initiating -> initiating(state, event)
        is LoginState.WaitingForBrowser -> waitingForBrowser(state, event)
        is LoginState.Polling -> polling(state, event)
        is LoginState.Expired -> startOver(state.serverUrl).takeIf { event == LoginEvent.StartOver }
        is LoginState.ChoosingPath -> choosingPath(state, event)
        is LoginState.CheckingPath -> checkingPath(state, event)
        is LoginState.ExistingVault -> existingVault(state, event)
        is LoginState.Done -> null
        LoginState.Cancelled -> cancelled(event)
    }

    private fun initiating(state: LoginState.Initiating, event: LoginEvent) =
        when (val result = (event as? LoginEvent.StartFinished)?.result) {
            is StartResult.Started -> LoginTransition(
                LoginState.WaitingForBrowser(state.serverUrl, result.start, startedAt = now()),
                LoginEffect.OpenPage(result.start.loginUrl),
            )
            is StartResult.Failed -> LoginTransition(LoginState.EnteringUrl(state.serverUrl, result.problem))
            null -> null
        }

    private fun waitingForBrowser(state: LoginState.WaitingForBrowser, event: LoginEvent) = when (event) {
        LoginEvent.Returned, LoginEvent.CheckRequested -> state.unlessExpired {
            LoginTransition(
                LoginState.Polling(state.serverUrl, state.start, state.startedAt),
                LoginEffect.Poll(state.start),
            )
        }
        LoginEvent.PageRequested -> state.unlessExpired {
            LoginTransition(state, LoginEffect.OpenPage(state.start.loginUrl))
        }
        LoginEvent.StartOver -> startOver(state.serverUrl)
        else -> null
    }

    private fun polling(state: LoginState.Polling, event: LoginEvent): LoginTransition? {
        if (state.renewed != null) return renewing(state, state.renewed, event)
        val waiting = LoginState.WaitingForBrowser(state.serverUrl, state.start, state.startedAt)
        return when (val result = (event as? LoginEvent.PollFinished)?.result) {
            is PollResult.Granted -> {
                val account = result.account
                val isSame = account.serverUrl == previous?.serverUrl && account.loginName == previous.loginName
                if (isSame) {
                    LoginTransition(state.copy(renewed = account), LoginEffect.Renew(account))
                } else {
                    LoginTransition(LoginState.ChoosingPath(account, enteredServer = state.otherServer(account)))
                }
            }
            PollResult.NotYet -> waiting.unlessExpired { LoginTransition(waiting.copy(notGranted = true)) }
            is PollResult.Failed -> LoginTransition(waiting.copy(problem = result.problem))
            null -> null
        }
    }

    private fun renewing(state: LoginState.Polling, account: NextcloudAccount, event: LoginEvent) =
        when (val result = (event as? LoginEvent.ConnectFinished)?.result) {
            is ConnectResult.Connected -> LoginTransition(LoginState.Done())
            is ConnectResult.Failed -> {
                val path = previous?.path ?: RemotePath.DEFAULT
                LoginTransition(
                    LoginState.ChoosingPath(account, path.toString(), result.problem, state.otherServer(account)),
                )
            }
            else -> null
        }

    /** If the user cancels while the app asks, the answer can still be a password, which nobody would use. */
    private fun cancelled(event: LoginEvent): LoginTransition? {
        val granted = (event as? LoginEvent.PollFinished)?.result as? PollResult.Granted
        return granted?.let { LoginTransition(LoginState.Cancelled, LoginEffect.Revoke(it.account)) }
    }

    private fun startOver(serverUrl: String) = LoginTransition(LoginState.EnteringUrl(serverUrl))

    private fun LoginState.WaitingForBrowser.unlessExpired(transition: () -> LoginTransition) =
        if (now() - startedAt >= LIFETIME) LoginTransition(LoginState.Expired(serverUrl)) else transition()

    companion object {
        /** How long Nextcloud keeps a login that was started. */
        val LIFETIME = 20.minutes
    }
}

/** The address that the user has entered, if the server of [account] uses another one. */
private fun LoginState.Polling.otherServer(account: NextcloudAccount) = serverUrl.takeIf { it != account.serverUrl }

private fun enteringUrl(state: LoginState.EnteringUrl, event: LoginEvent) = when (event) {
    is LoginEvent.UrlChanged -> LoginTransition(LoginState.EnteringUrl(event.input))
    LoginEvent.UrlConfirmed -> when (val address = ServerAddress.parse(state.input)) {
        is ServerAddress.Valid ->
            LoginTransition(LoginState.Initiating(address.url), LoginEffect.Start(address.url))
        is ServerAddress.Invalid -> LoginTransition(state.copy(problem = address.problem))
    }
    else -> null
}

private fun choosingPath(state: LoginState.ChoosingPath, event: LoginEvent) = when (event) {
    is LoginEvent.PathChanged -> LoginTransition(state.copy(input = event.input, problem = null))
    LoginEvent.PathConfirmed -> when (val path = RemotePath.parse(state.input)) {
        null -> LoginTransition(state.copy(problem = ConnectProblem.InvalidPath))
        else -> LoginTransition(
            LoginState.CheckingPath(state.account, path, state.enteredServer),
            LoginEffect.CheckPath(state.account, path),
        )
    }
    else -> null
}

private fun checkingPath(state: LoginState.CheckingPath, event: LoginEvent) =
    when (val result = (event as? LoginEvent.ConnectFinished)?.result) {
        is ConnectResult.Connected -> LoginTransition(LoginState.Done(result.openedVault))
        is ConnectResult.Found -> LoginTransition(
            LoginState.ExistingVault(state.account, state.path, result.vault, enteredServer = state.enteredServer),
        )
        is ConnectResult.Failed -> LoginTransition(
            LoginState.ChoosingPath(state.account, state.path.toString(), result.problem, state.enteredServer),
        )
        null -> null
    }

private fun existingVault(state: LoginState.ExistingVault, event: LoginEvent) = when {
    state.isBusy -> when (val result = (event as? LoginEvent.ConnectFinished)?.result) {
        is ConnectResult.Connected -> LoginTransition(LoginState.Done(result.openedVault))
        is ConnectResult.Found -> LoginTransition(state.copy(found = result.vault, isBusy = false))
        is ConnectResult.Failed -> LoginTransition(state.copy(isBusy = false, problem = result.problem))
        null -> null
    }
    event is LoginEvent.PassphraseEntered -> LoginTransition(
        state.copy(isBusy = true, problem = null),
        LoginEffect.UseExisting(state.account, state.path, event.hash),
    )
    event == LoginEvent.OtherPath ->
        LoginTransition(
            LoginState.ChoosingPath(state.account, state.path.toString(), enteredServer = state.enteredServer),
        )
    else -> null
}
