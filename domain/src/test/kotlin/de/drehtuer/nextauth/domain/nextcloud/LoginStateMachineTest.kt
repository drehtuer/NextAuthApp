package de.drehtuer.nextauth.domain.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginState.Cancelled
import de.drehtuer.nextauth.domain.nextcloud.LoginState.CheckingPath
import de.drehtuer.nextauth.domain.nextcloud.LoginState.ChoosingPath
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Done
import de.drehtuer.nextauth.domain.nextcloud.LoginState.EnteringUrl
import de.drehtuer.nextauth.domain.nextcloud.LoginState.ExistingVault
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Expired
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Initiating
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Polling
import de.drehtuer.nextauth.domain.nextcloud.LoginState.WaitingForBrowser
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

/** Every pair of state and event. A pair that is not in [handled] has to be ignored. */
class LoginStateMachineTest {
    private val now = Instant.fromEpochSeconds(1_800_000_000)
    private val server = "https://cloud.example.org"
    private val path = RemotePath(listOf("Folder"), "vault.kdbx")
    private val renewedAccount = NextcloudAccount(server, "bob", "app-password of bob")
    private val machine = LoginStateMachine(PreviousConnection(server, "bob", path)) { now }
    private val hash = PassphraseHash.of("the passphrase")
    private val onEmptyPhone = FoundVault(isPhoneEmpty = true, hasSamePassphrase = false)
    private val besideVault = FoundVault(isPhoneEmpty = false, hasSamePassphrase = true)
    private val unreachable = ConnectProblem.Other(SyncProblem.UNREACHABLE)
    private val fresh = now - LoginStateMachine.LIFETIME + 1.seconds
    private val old = now - LoginStateMachine.LIFETIME

    private val states = mapOf(
        "entering" to EnteringUrl("Cloud.example.org", LoginProblem.UNREACHABLE),
        "entering http" to EnteringUrl("http://cloud.example.org"),
        "initiating" to Initiating(server),
        "waiting" to WaitingForBrowser(server, TEST_LOGIN, fresh, notGranted = true),
        "waiting too long" to WaitingForBrowser(server, TEST_LOGIN, old),
        "polling" to Polling(server, TEST_LOGIN, fresh),
        "polling too late" to Polling(server, TEST_LOGIN, old),
        "expired" to Expired(server),
        "renewing" to Polling(server, TEST_LOGIN, fresh, renewedAccount),
        "choosing" to ChoosingPath(TEST_ACCOUNT, problem = ConnectProblem.NoVault),
        "choosing wrongly" to ChoosingPath(TEST_ACCOUNT, "folder/"),
        "checking" to CheckingPath(TEST_ACCOUNT, path),
        "existing" to ExistingVault(TEST_ACCOUNT, path, onEmptyPhone, problem = ConnectProblem.WrongPassphrase),
        "opening" to ExistingVault(TEST_ACCOUNT, path, onEmptyPhone, isBusy = true),
        "merging" to ExistingVault(TEST_ACCOUNT, path, besideVault, isBusy = true),
        "done" to Done(),
        "cancelled" to Cancelled,
    )

    private val events = mapOf(
        "input" to LoginEvent.UrlChanged("new.example.org"),
        "confirm" to LoginEvent.UrlConfirmed,
        "started" to LoginEvent.StartFinished(StartResult.Started(TEST_LOGIN)),
        "start failed" to LoginEvent.StartFinished(StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)),
        "return" to LoginEvent.Returned,
        "check" to LoginEvent.CheckRequested,
        "page" to LoginEvent.PageRequested,
        "access" to LoginEvent.PollFinished(PollResult.Granted(TEST_ACCOUNT)),
        "same account" to LoginEvent.PollFinished(PollResult.Granted(renewedAccount)),
        "no access" to LoginEvent.PollFinished(PollResult.NotYet),
        "poll failed" to LoginEvent.PollFinished(PollResult.Failed(LoginProblem.UNREACHABLE)),
        "start over" to LoginEvent.StartOver,
        "path" to LoginEvent.PathChanged("other.kdbx"),
        "confirm path" to LoginEvent.PathConfirmed,
        "passphrase" to LoginEvent.PassphraseEntered(hash),
        "other path" to LoginEvent.OtherPath,
        "connected" to LoginEvent.ConnectFinished(ConnectResult.Connected()),
        "found" to LoginEvent.ConnectFinished(ConnectResult.Found(besideVault)),
        "connect failed" to LoginEvent.ConnectFinished(ConnectResult.Failed(unreachable)),
        "cancel" to LoginEvent.Cancel,
    )

    private val waiting = WaitingForBrowser(server, TEST_LOGIN, fresh)
    private val poll = LoginTransition(Polling(server, TEST_LOGIN, fresh), LoginEffect.Poll(TEST_LOGIN))
    private val openPage = LoginEffect.OpenPage(TEST_LOGIN.loginUrl)
    private val cancelled = LoginTransition(Cancelled)
    private val revoked = LoginTransition(Cancelled, LoginEffect.Revoke(TEST_ACCOUNT))

    private val renewing =
        LoginTransition(Polling(server, TEST_LOGIN, fresh, renewedAccount), LoginEffect.Renew(renewedAccount))
    private val done = LoginTransition(Done())
    private val opening = ExistingVault(TEST_ACCOUNT, path, onEmptyPhone, isBusy = true)
    private val merging = opening.copy(found = besideVault)

    private val handled = mapOf(
        ("entering" to "input") to LoginTransition(EnteringUrl("new.example.org")),
        ("entering" to "confirm") to LoginTransition(Initiating(server), LoginEffect.Start(server)),
        ("entering" to "cancel") to cancelled,
        ("entering http" to "input") to LoginTransition(EnteringUrl("new.example.org")),
        ("entering http" to "confirm") to
            LoginTransition(EnteringUrl("http://cloud.example.org", LoginProblem.NOT_HTTPS)),
        ("entering http" to "cancel") to cancelled,

        ("initiating" to "started") to LoginTransition(WaitingForBrowser(server, TEST_LOGIN, now), openPage),
        ("initiating" to "start failed") to LoginTransition(EnteringUrl(server, LoginProblem.NOT_NEXTCLOUD)),
        ("initiating" to "cancel") to cancelled,

        ("waiting" to "return") to poll,
        ("waiting" to "check") to poll,
        ("waiting" to "page") to LoginTransition(waiting.copy(notGranted = true), openPage),
        ("waiting" to "start over") to LoginTransition(EnteringUrl(server)),
        ("waiting" to "cancel") to cancelled,
        ("waiting too long" to "return") to LoginTransition(Expired(server)),
        ("waiting too long" to "check") to LoginTransition(Expired(server)),
        ("waiting too long" to "page") to LoginTransition(Expired(server)),
        ("waiting too long" to "start over") to LoginTransition(EnteringUrl(server)),
        ("waiting too long" to "cancel") to cancelled,

        ("polling" to "access") to LoginTransition(ChoosingPath(TEST_ACCOUNT)),
        ("polling" to "same account") to renewing,
        ("polling" to "no access") to LoginTransition(waiting.copy(notGranted = true)),
        ("polling" to "poll failed") to LoginTransition(waiting.copy(problem = LoginProblem.UNREACHABLE)),
        ("polling" to "cancel") to cancelled,
        ("polling too late" to "access") to LoginTransition(ChoosingPath(TEST_ACCOUNT)),
        ("polling too late" to "same account") to
            renewing.copy(state = Polling(server, TEST_LOGIN, old, renewedAccount)),
        ("polling too late" to "no access") to LoginTransition(Expired(server)),
        ("polling too late" to "poll failed") to
            LoginTransition(waiting.copy(startedAt = old, problem = LoginProblem.UNREACHABLE)),
        ("polling too late" to "cancel") to cancelled,

        ("expired" to "start over") to LoginTransition(EnteringUrl(server)),
        ("expired" to "cancel") to cancelled,

        ("renewing" to "connected") to done,
        ("renewing" to "connect failed") to
            LoginTransition(ChoosingPath(renewedAccount, "Folder/vault.kdbx", unreachable)),
        ("renewing" to "cancel") to LoginTransition(Cancelled, LoginEffect.Revoke(renewedAccount)),

        ("choosing" to "path") to LoginTransition(ChoosingPath(TEST_ACCOUNT, "other.kdbx")),
        ("choosing" to "confirm path") to LoginTransition(
            CheckingPath(TEST_ACCOUNT, RemotePath.DEFAULT),
            LoginEffect.CheckPath(TEST_ACCOUNT, RemotePath.DEFAULT),
        ),
        ("choosing" to "cancel") to revoked,
        ("choosing wrongly" to "path") to LoginTransition(ChoosingPath(TEST_ACCOUNT, "other.kdbx")),
        ("choosing wrongly" to "confirm path") to
            LoginTransition(ChoosingPath(TEST_ACCOUNT, "folder/", ConnectProblem.InvalidPath)),
        ("choosing wrongly" to "cancel") to revoked,

        ("checking" to "connected") to done,
        ("checking" to "found") to LoginTransition(ExistingVault(TEST_ACCOUNT, path, besideVault)),
        ("checking" to "connect failed") to
            LoginTransition(ChoosingPath(TEST_ACCOUNT, "Folder/vault.kdbx", unreachable)),
        ("checking" to "cancel") to revoked,

        ("existing" to "passphrase") to
            LoginTransition(opening, LoginEffect.UseExisting(TEST_ACCOUNT, path, hash)),
        ("existing" to "other path") to LoginTransition(ChoosingPath(TEST_ACCOUNT, "Folder/vault.kdbx")),
        ("existing" to "cancel") to revoked,

        ("opening" to "connected") to done,
        ("opening" to "found") to LoginTransition(ExistingVault(TEST_ACCOUNT, path, besideVault)),
        ("opening" to "connect failed") to
            LoginTransition(opening.copy(isBusy = false, problem = unreachable)),
        // Only here can a vault have been stored on the empty phone.
        ("opening" to "cancel") to
            LoginTransition(Cancelled, LoginEffect.Revoke(TEST_ACCOUNT, removesVault = true)),
        ("merging" to "connected") to done,
        ("merging" to "found") to LoginTransition(merging.copy(isBusy = false)),
        ("merging" to "connect failed") to
            LoginTransition(merging.copy(isBusy = false, problem = unreachable)),
        ("merging" to "cancel") to revoked,

        // The user cancelled while the app was asking, and the answer is that access was granted.
        ("cancelled" to "access") to revoked,
        ("cancelled" to "same account") to LoginTransition(Cancelled, LoginEffect.Revoke(renewedAccount)),
    )

    @TestFactory
    fun `every pair of state and event`(): List<DynamicTest> = states.flatMap { (stateName, state) ->
        events.map { (eventName, event) ->
            val expected = handled[stateName to eventName]
            DynamicTest.dynamicTest("$stateName, $eventName" + if (expected == null) " (ignored)" else "") {
                assertEquals(expected ?: LoginTransition(state), machine.transition(state, event))
            }
        }
    }

    @Test
    fun `the table names only pairs that exist`() {
        assertTrue(handled.keys.all { (state, event) -> state in states && event in events })
    }

    @Test
    fun `the text forms contain no secret and no account`() {
        val shown = (
            states.values + PreviousConnection(server, "bob", path) +
                events.values.filter { it !is LoginEvent.UrlChanged } +
                handled.values
            )
            .joinToString()
        for (secret in listOf("page-token", "poll-token", "alice", "bob", "app-password")) {
            assertTrue(secret !in shown, secret)
        }
    }

    private val entered = "https://nextcloud.example.org"

    private fun LoginStateMachine.after(state: LoginState, vararg events: String) =
        events.map(this@LoginStateMachineTest.events::getValue)
            .fold(state) { current, event -> transition(current, event).state }

    @Test
    fun `another address than the entered one is remembered until the vault is sent`() {
        val state = machine.after(Polling(entered, TEST_LOGIN, now), "access")
        assertEquals(ChoosingPath(TEST_ACCOUNT, enteredServer = entered), state)
        val other = machine.after(state, "path")
        assertEquals(ChoosingPath(TEST_ACCOUNT, "other.kdbx", enteredServer = entered), other)
        assertEquals(
            ChoosingPath(TEST_ACCOUNT, "other.kdbx", unreachable, entered),
            machine.after(other, "confirm path", "connect failed"),
        )
        val back = ChoosingPath(TEST_ACCOUNT, "other.kdbx", enteredServer = entered)
        assertEquals(back, machine.after(other, "confirm path", "found", "other path"))
        assertEquals(
            back,
            machine.after(other, "confirm path", "found", "passphrase", "connect failed", "other path"),
        )
        assertEquals(back, machine.after(other, "confirm path", "found", "passphrase", "found", "other path"))
    }

    @Test
    fun `another address than the entered one is remembered if the same account cannot be stored`() {
        assertEquals(
            ChoosingPath(renewedAccount, path.toString(), unreachable, entered),
            machine.after(Polling(entered, TEST_LOGIN, now), "same account", "connect failed"),
        )
    }
}
