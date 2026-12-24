package de.drehtuer.nextauth.domain.nextcloud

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

    data class Polling(val serverUrl: String, val start: LoginStart, val startedAt: Instant) : LoginState

    data class Expired(val serverUrl: String) : LoginState

    /** Access was granted. Nothing is stored yet, because the connection is not complete. */
    data class Granted(val account: NextcloudAccount) : LoginState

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

    data object Cancel : LoginEvent
}

/** What has to happen after a transition. */
sealed interface LoginEffect {
    data class Start(val serverUrl: String) : LoginEffect

    data class OpenPage(val url: String) : LoginEffect {
        override fun toString(): String = "OpenPage(hidden)"
    }

    data class Poll(val start: LoginStart) : LoginEffect

    data class Revoke(val account: NextcloudAccount) : LoginEffect
}

data class LoginTransition(val state: LoginState, val effect: LoginEffect? = null)

/** Decides each step of the login. The clock [now] is only needed to notice that the login has expired. */
class LoginStateMachine(private val now: () -> Instant) {
    /** The state after [event], and what to do. Events that do not fit the state are ignored. */
    fun transition(state: LoginState, event: LoginEvent): LoginTransition =
        (if (event == LoginEvent.Cancel) cancel(state) else step(state, event)) ?: LoginTransition(state)

    private fun cancel(state: LoginState): LoginTransition? = when (state) {
        LoginState.Cancelled -> null
        is LoginState.Granted -> LoginTransition(LoginState.Cancelled, LoginEffect.Revoke(state.account))
        else -> LoginTransition(LoginState.Cancelled)
    }

    private fun step(state: LoginState, event: LoginEvent): LoginTransition? = when (state) {
        is LoginState.EnteringUrl -> enteringUrl(state, event)
        is LoginState.Initiating -> initiating(state, event)
        is LoginState.WaitingForBrowser -> waitingForBrowser(state, event)
        is LoginState.Polling -> polling(state, event)
        is LoginState.Expired -> startOver(state.serverUrl).takeIf { event == LoginEvent.StartOver }
        is LoginState.Granted -> null
        LoginState.Cancelled -> cancelled(event)
    }

    private fun enteringUrl(state: LoginState.EnteringUrl, event: LoginEvent) = when (event) {
        is LoginEvent.UrlChanged -> LoginTransition(LoginState.EnteringUrl(event.input))
        LoginEvent.UrlConfirmed -> when (val address = ServerAddress.parse(state.input)) {
            is ServerAddress.Valid ->
                LoginTransition(LoginState.Initiating(address.url), LoginEffect.Start(address.url))
            is ServerAddress.Invalid -> LoginTransition(state.copy(problem = address.problem))
        }
        else -> null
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
        val waiting = LoginState.WaitingForBrowser(state.serverUrl, state.start, state.startedAt)
        return when (val result = (event as? LoginEvent.PollFinished)?.result) {
            is PollResult.Granted -> LoginTransition(LoginState.Granted(result.account))
            PollResult.NotYet -> waiting.unlessExpired { LoginTransition(waiting.copy(notGranted = true)) }
            is PollResult.Failed -> LoginTransition(waiting.copy(problem = result.problem))
            null -> null
        }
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
