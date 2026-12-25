package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.FakePhone
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.takeOver
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The whole way from the login to the synchronised vault, with the fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginsTest {
    private val passphrase = "the passphrase"
    private val phone = FakePhone()
    private val server = phone.nextcloud
    private val process by lazy { phone.Process() }
    private val logins get() = process.logins
    private val state get() = checkNotNull(logins.current).controller.state.value

    private fun dispatch(vararg events: LoginEvent) =
        events.forEach { checkNotNull(logins.current).controller.dispatch(it) }

    /** Logs in in the browser and comes back. */
    private fun logIn() {
        logins.focusChanged(true)
        logins.begin()
        dispatch(LoginEvent.UrlChanged("cloud.example.org"), LoginEvent.UrlConfirmed)
        logins.focusChanged(false)
        server.logins.pollResult = PollResult.Granted(TEST_ACCOUNT)
        logins.focusChanged(true)
    }

    @Test
    fun `a vault on the phone is uploaded and synchronised from then on`() = runTest {
        phone.dispatcher = UnconfinedTestDispatcher(testScheduler)
        phone.store(testVault(), passphrase)
        process.lock.unlock(passphrase)
        logIn()
        dispatch(LoginEvent.PathConfirmed)
        assertEquals(LoginState.Done(), state)
        assertContentEquals(phone.files.vault, server.remote.file)
        assertEquals(TEST_ACCOUNT, phone.credentials.account)
        assertEquals(SyncState.Idle, process.connection.status.value.state)
        assertEquals("alice", process.connection.status.value.account?.loginName)
        process.lock.session.value?.change { it.copy(entries = it.entries.drop(1)) }
        advanceUntilIdle()
        assertContentEquals(phone.files.vault, server.remote.file)
        // Forgetting a login that is done does not end the connection.
        logins.drop()
        assertNull(logins.current)
        assertNotNull(phone.credentials.account)
    }

    @Test
    fun `an empty phone opens the vault of the server`() = runTest {
        val file = phone.codec.encode(testVault(), PassphraseHash.of(passphrase))
        server.remote.put(file)
        logIn()
        dispatch(LoginEvent.PathConfirmed)
        dispatch(LoginEvent.PassphraseEntered(PassphraseHash.of(passphrase)))
        assertIs<LockState.Unlocked>(process.lock.state.value)
        assertNotNull(process.lock.session.value)
        assertContentEquals(file, phone.files.vault)
        assertEquals(SyncState.Idle, process.connection.status.value.state)
    }

    @Test
    fun `signing in again keeps the path and goes on synchronising`() = runTest {
        phone.store(testVault(), passphrase)
        phone.connect()
        server.remote.problem = RemoteProblem.ACCESS_REJECTED
        process.lock.unlock(passphrase)
        assertEquals(SyncState.SignedOut, process.sync.state.value)
        server.remote.problem = null
        val account = TEST_ACCOUNT.copy(appPassword = "another")
        server.logins.pollResult = PollResult.Granted(account)
        val login = logins.begin()
        assertEquals(LoginState.EnteringUrl(TEST_ACCOUNT.serverUrl), state)
        assertEquals(RemotePath.DEFAULT, login.previous?.path)
        dispatch(LoginEvent.UrlConfirmed, LoginEvent.CheckRequested)
        assertEquals(LoginState.Done(), state)
        assertEquals(account, phone.credentials.account)
        assertEquals(SyncState.Idle, process.sync.state.value)
    }

    @Test
    fun `a login that is dropped is cancelled and revoked`() = runTest {
        phone.store(testVault(), passphrase)
        process.lock.unlock(passphrase)
        logIn()
        val login = checkNotNull(logins.current)
        logins.drop()
        assertEquals(LoginState.Cancelled, login.controller.state.value)
        assertEquals("revoke app-password", server.logins.requests.last())
        assertNull(phone.credentials.account)
        assertEquals(SyncState.NotConnected, process.sync.state.value)
    }

    @Test
    fun `if the access of a cancelled login cannot be revoked, the user can know it`() = runTest {
        logIn()
        logins.drop()
        assertNull(process.connection.leftAccess.value)
        logIn()
        server.logins.canRevoke = false
        logins.drop()
        assertEquals(LeftAccess.LOGIN, process.connection.leftAccess.value)
    }

    @Test
    fun `a new login takes the place of the one before`() {
        val first = logins.begin()
        assertNotSame(first, logins.begin())
        assertEquals(LoginState.Cancelled, first.controller.state.value)
    }

    @Test
    fun `while the app is locked the login is not checked`() = runTest {
        phone.store(testVault(), passphrase)
        process.lock.unlock(passphrase)
        logins.focusChanged(true)
        logins.begin()
        dispatch(LoginEvent.UrlChanged("cloud.example.org"), LoginEvent.UrlConfirmed)
        logins.focusChanged(false)
        process.lock.lock()
        logins.focusChanged(true)
        assertEquals(1, server.logins.requests.size)
        process.lock.unlock(passphrase)
        assertEquals("poll poll-token", server.logins.requests.last())
    }

    @Test
    fun `a waiting login continues after the app was ended`() {
        assertEquals(emptyMap(), logins.savedValues())
        assertFalse(logins.restore(emptyMap()))
        logins.begin()
        dispatch(LoginEvent.UrlChanged("cloud.example.org"), LoginEvent.UrlConfirmed)
        val values = logins.savedValues()
        val next = phone.Process().logins
        assertTrue(next.restore(values))
        val login = checkNotNull(next.current)
        assertIs<LoginState.WaitingForBrowser>(login.controller.state.value)
        // A login that is in progress is not replaced.
        assertFalse(next.restore(values))
        assertSame(login, next.current)
    }

    @Test
    fun `only a phone without a vault takes over an open one`() = runTest {
        phone.store(testVault(), passphrase)
        process.lock.unlock(passphrase)
        val session = checkNotNull(process.lock.session.value)
        val other = FakePhone().apply { store(testVault(), passphrase) }.Process()
        other.lock.unlock(passphrase)
        process.lock.takeOver(checkNotNull(other.lock.session.value))
        assertSame(session, process.lock.session.value)
    }
}
