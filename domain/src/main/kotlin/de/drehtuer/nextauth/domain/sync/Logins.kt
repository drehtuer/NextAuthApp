package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.takeOver
import de.drehtuer.nextauth.domain.nextcloud.Connector
import de.drehtuer.nextauth.domain.nextcloud.LoginController
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.LoginStateMachine
import de.drehtuer.nextauth.domain.nextcloud.PreviousConnection
import de.drehtuer.nextauth.domain.nextcloud.savedLogin
import de.drehtuer.nextauth.domain.nextcloud.toSavedValues
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One login. The user signs in again if there is a [previous] connection. */
class Login(val controller: LoginController, val previous: PreviousConnection?)

/** Holds the login that is in progress, also while the app is locked, and starts the connection when it is done. */
class Logins(
    private val service: LoginFlowService,
    private val connector: Connector,
    private val connection: NextcloudConnection,
    private val lock: LockController,
    private val now: () -> Instant,
    private val scope: CoroutineScope,
) {
    private var isInFocus = false

    /** The login in progress. It stays after it is done, until [drop]. */
    var current: Login? = null
        private set

    init {
        scope.launch { lock.state.collect { tellLogin() } }
    }

    /** Begins a new login, which starts with [initial] or with the address of the server. */
    fun begin(initial: LoginState? = null): Login {
        drop()
        val previous = connection.previous()
        val controller = LoginController(
            LoginStateMachine(previous, now),
            service,
            connector,
            scope,
            initial ?: LoginState.EnteringUrl(previous?.serverUrl.orEmpty()),
            connection::loginLeft,
        )
        return Login(controller, previous).also {
            current = it
            scope.launch { follow(controller) }
            tellLogin()
        }
    }

    private suspend fun follow(login: LoginController) {
        val end = login.state.first { it is LoginState.Done || it == LoginState.Cancelled }
        if (end !is LoginState.Done) return
        connection.connected()
        end.openedVault?.let(lock::takeOver)
    }

    /** Forgets the login, and cancels it if it is not done. */
    fun drop() {
        current?.controller?.dispatch(LoginEvent.Cancel)
        current = null
    }

    /** The app has got or lost the focus, which tells when the user is back from the browser. */
    fun focusChanged(isInFocus: Boolean) {
        this.isInFocus = isInFocus
        tellLogin()
    }

    private fun tellLogin() {
        val state = lock.state.value
        current?.controller?.appChanged(isInFocus, locked = state is LockState.Locked || state is LockState.Opening)
    }

    /** The login as values for [restore], if Android ends the app while the browser is open. */
    fun savedValues(): Map<String, String> = current?.controller?.state?.value?.toSavedValues().orEmpty()

    /** Continues the login of the [values], unless there is another one. False if there is none in them. */
    fun restore(values: Map<String, String>): Boolean {
        val saved = savedLogin(values)
        if (current != null || saved == null) return false
        begin(saved)
        return true
    }
}
