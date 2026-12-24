package de.drehtuer.nextauth.domain.nextcloud

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Runs the [LoginStateMachine] and carries out its effects. It belongs to the process and not to the open vault, so
 * that a login continues after the app was locked.
 */
class LoginController(
    private val machine: LoginStateMachine,
    private val service: LoginFlowService,
    private val scope: CoroutineScope,
    initial: LoginState = LoginState.EnteringUrl(),
) {
    private val current = MutableStateFlow(initial)
    private val pageRequests = Channel<String>(Channel.CONFLATED)
    private var canCheck = false

    val state: StateFlow<LoginState> = current.asStateFlow()

    /** The login pages to open in the browser, each of them once. */
    val pages: Flow<String> = pageRequests.receiveAsFlow()

    /** Applies [event]. Can be called on every thread. */
    fun dispatch(event: LoginEvent) {
        val effect = synchronized(this) {
            val transition = machine.transition(current.value, event)
            current.value = transition.state
            transition.effect
        }
        effect?.let(::carryOut)
    }

    /**
     * To be called whenever the app gets or loses the focus, and when it is locked or unlocked. The login is checked
     * once each time the app is back in focus and not [locked].
     */
    fun appChanged(inFocus: Boolean, locked: Boolean) {
        val returned = synchronized(this) {
            val before = canCheck
            canCheck = inFocus && !locked
            canCheck && !before
        }
        if (returned) dispatch(LoginEvent.Returned)
    }

    private fun carryOut(effect: LoginEffect) {
        when (effect) {
            is LoginEffect.Start ->
                scope.launch { dispatch(LoginEvent.StartFinished(service.start(effect.serverUrl))) }
            is LoginEffect.OpenPage -> pageRequests.trySend(effect.url)
            is LoginEffect.Poll -> scope.launch { dispatch(LoginEvent.PollFinished(service.poll(effect.start))) }
            is LoginEffect.Revoke -> scope.launch { service.revoke(effect.account) }
        }
    }
}
