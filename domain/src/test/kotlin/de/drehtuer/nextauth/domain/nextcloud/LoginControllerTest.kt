package de.drehtuer.nextauth.domain.nextcloud

import de.drehtuer.nextauth.domain.vault.PassphraseHash
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginControllerTest {
    private var now = Instant.fromEpochSeconds(1_800_000_000)
    private val service = FakeLoginFlowService()
    private val server = "https://cloud.example.org"
    private val waiting = LoginState.WaitingForBrowser(server, TEST_LOGIN, now)
    private val started = listOf("start $server")
    private var previous: PreviousConnection? = null
    private var connectResult: ConnectResult = ConnectResult.Connected()

    /** Records its calls among those of the service. */
    private val connector = object : Connector {
        override suspend fun check(account: NextcloudAccount, path: RemotePath) = answer("check $path")

        override suspend fun useExisting(account: NextcloudAccount, path: RemotePath, hash: PassphraseHash) =
            answer("use $path")

        override suspend fun renew(account: NextcloudAccount) = answer("renew")

        override suspend fun forget(account: NextcloudAccount, removesVault: Boolean) {
            service.requests += "forget $removesVault"
        }

        private suspend fun answer(request: String): ConnectResult {
            service.requests += request
            service.duringRequest()
            return connectResult
        }
    }

    private fun TestScope.controller(initial: LoginState = LoginState.EnteringUrl()) =
        LoginController(LoginStateMachine(previous) { now }, service, connector, backgroundScope, initial)

    private fun TestScope.dispatch(controller: LoginController, event: LoginEvent) {
        controller.dispatch(event)
        runCurrent()
    }

    private fun TestScope.appChanged(controller: LoginController, inFocus: Boolean, locked: Boolean = false) {
        controller.appChanged(inFocus, locked)
        runCurrent()
    }

    /** A login whose page is open in the browser, in front of the app. */
    private suspend fun TestScope.browserInFront(): LoginController {
        val controller = controller()
        appChanged(controller, inFocus = true)
        dispatch(controller, LoginEvent.UrlChanged("Cloud.example.org/"))
        dispatch(controller, LoginEvent.UrlConfirmed)
        assertEquals(TEST_LOGIN.loginUrl, controller.pages.first())
        appChanged(controller, inFocus = false)
        return controller
    }

    @Test
    fun `no request is sent while the browser is in front`() = runTest {
        val controller = browserInFront()
        now += 19.minutes
        testScheduler.advanceTimeBy(19.minutes)
        appChanged(controller, inFocus = false, locked = true)
        appChanged(controller, inFocus = false, locked = false)
        assertEquals(started, service.requests)
        assertEquals(waiting, controller.state.value)
    }

    @Test
    fun `one check follows when the app is in focus again`() = runTest {
        val controller = browserInFront()
        service.pollResult = PollResult.Granted(TEST_ACCOUNT)
        repeat(2) { appChanged(controller, inFocus = true) }
        assertEquals(started + "poll poll-token", service.requests)
        assertEquals(LoginState.ChoosingPath(TEST_ACCOUNT), controller.state.value)
    }

    @Test
    fun `after returning too early the login continues with the second return`() = runTest {
        val controller = browserInFront()
        appChanged(controller, inFocus = true)
        assertEquals(waiting.copy(notGranted = true), controller.state.value)
        appChanged(controller, inFocus = false)
        service.pollResult = PollResult.Granted(TEST_ACCOUNT)
        appChanged(controller, inFocus = true)
        assertEquals(LoginState.ChoosingPath(TEST_ACCOUNT), controller.state.value)
        assertEquals(2, service.requests.count { it == "poll poll-token" })
    }

    @Test
    fun `if the app was locked meanwhile, the check follows after unlocking`() = runTest {
        val controller = browserInFront()
        appChanged(controller, inFocus = false, locked = true)
        appChanged(controller, inFocus = true, locked = true)
        assertEquals(started, service.requests)
        appChanged(controller, inFocus = true, locked = false)
        assertEquals(started + "poll poll-token", service.requests)
    }

    @Test
    fun `a login continues after the app was ended`() = runTest {
        val saved = browserInFront().state.value.toSavedValues()
        service.pollResult = PollResult.Granted(TEST_ACCOUNT)
        val controller = controller(checkNotNull(savedLogin(saved)))
        appChanged(controller, inFocus = true, locked = true)
        appChanged(controller, inFocus = true)
        assertEquals(LoginState.ChoosingPath(TEST_ACCOUNT), controller.state.value)
    }

    @Test
    fun `an expired login is not asked for`() = runTest {
        val controller = browserInFront()
        now += 20.minutes
        appChanged(controller, inFocus = true)
        assertEquals(LoginState.Expired(server), controller.state.value)
        assertEquals(started, service.requests)
    }

    @Test
    fun `a failure to start opens no browser`() = runTest {
        service.startResult = StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)
        val controller = controller(LoginState.EnteringUrl(server))
        dispatch(controller, LoginEvent.UrlConfirmed)
        assertEquals(LoginState.EnteringUrl(server, LoginProblem.NOT_NEXTCLOUD), controller.state.value)
        service.startResult = StartResult.Started(TEST_LOGIN)
        dispatch(controller, LoginEvent.UrlConfirmed)
        assertIs<LoginState.WaitingForBrowser>(controller.state.value)
        assertEquals(TEST_LOGIN.loginUrl, controller.pages.first())
    }

    @Test
    fun `access that is granted while the user cancels is revoked`() = runTest {
        val answer = CompletableDeferred<Unit>()
        service.duringRequest = { answer.await() }
        service.pollResult = PollResult.Granted(TEST_ACCOUNT)
        val controller = controller(waiting)
        dispatch(controller, LoginEvent.CheckRequested)
        dispatch(controller, LoginEvent.Cancel)
        assertEquals(listOf("poll poll-token"), service.requests)
        answer.complete(Unit)
        runCurrent()
        assertEquals(listOf("poll poll-token", "forget false", "revoke app-password"), service.requests)
        assertEquals(LoginState.Cancelled, controller.state.value)
    }

    @Test
    fun `after the login the vault is connected`() = runTest {
        val controller = controller(LoginState.ChoosingPath(TEST_ACCOUNT))
        connectResult = ConnectResult.Found(FoundVault(isPhoneEmpty = true, hasSamePassphrase = false))
        dispatch(controller, LoginEvent.PathConfirmed)
        assertIs<LoginState.ExistingVault>(controller.state.value)
        connectResult = ConnectResult.Connected()
        dispatch(controller, LoginEvent.PassphraseEntered(PassphraseHash.of("the passphrase")))
        assertEquals(LoginState.Done(), controller.state.value)
        assertEquals(listOf("check NextAuth/auth.kdbx", "use NextAuth/auth.kdbx"), service.requests)
    }

    @Test
    fun `signing in again with the same account needs no path`() = runTest {
        previous = PreviousConnection(server, TEST_ACCOUNT.loginName, RemotePath.DEFAULT)
        service.pollResult = PollResult.Granted(TEST_ACCOUNT)
        val controller = controller(waiting)
        dispatch(controller, LoginEvent.CheckRequested)
        assertEquals(LoginState.Done(), controller.state.value)
        assertEquals(listOf("poll poll-token", "renew"), service.requests)
    }

    @Test
    fun `cancelling first stops what is running, and then takes everything back`() = runTest {
        val found = FoundVault(isPhoneEmpty = true, hasSamePassphrase = false)
        val controller = controller(LoginState.ExistingVault(TEST_ACCOUNT, RemotePath.DEFAULT, found))
        val upload = CompletableDeferred<Unit>()
        service.duringRequest = { withContext(NonCancellable) { upload.await() } }
        dispatch(controller, LoginEvent.PassphraseEntered(PassphraseHash.of("the passphrase")))
        dispatch(controller, LoginEvent.Cancel)
        assertEquals(LoginState.Cancelled, controller.state.value)
        assertEquals(listOf("use NextAuth/auth.kdbx"), service.requests)
        upload.complete(Unit)
        runCurrent()
        assertEquals(listOf("use NextAuth/auth.kdbx", "forget true", "revoke app-password"), service.requests)
        assertEquals(LoginState.Cancelled, controller.state.value)
    }
}
