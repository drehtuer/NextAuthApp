package de.drehtuer.nextauth.domain.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginState.Cancelled
import de.drehtuer.nextauth.domain.nextcloud.LoginState.EnteringUrl
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Expired
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Granted
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Initiating
import de.drehtuer.nextauth.domain.nextcloud.LoginState.Polling
import de.drehtuer.nextauth.domain.nextcloud.LoginState.WaitingForBrowser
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
    private val machine = LoginStateMachine { now }
    private val server = "https://cloud.example.org"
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
        "granted" to Granted(TEST_ACCOUNT),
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
        "no access" to LoginEvent.PollFinished(PollResult.NotYet),
        "poll failed" to LoginEvent.PollFinished(PollResult.Failed(LoginProblem.UNREACHABLE)),
        "start over" to LoginEvent.StartOver,
        "cancel" to LoginEvent.Cancel,
    )

    private val waiting = WaitingForBrowser(server, TEST_LOGIN, fresh)
    private val poll = LoginTransition(Polling(server, TEST_LOGIN, fresh), LoginEffect.Poll(TEST_LOGIN))
    private val openPage = LoginEffect.OpenPage(TEST_LOGIN.loginUrl)
    private val cancelled = LoginTransition(Cancelled)
    private val revoked = LoginTransition(Cancelled, LoginEffect.Revoke(TEST_ACCOUNT))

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

        ("polling" to "access") to LoginTransition(Granted(TEST_ACCOUNT)),
        ("polling" to "no access") to LoginTransition(waiting.copy(notGranted = true)),
        ("polling" to "poll failed") to LoginTransition(waiting.copy(problem = LoginProblem.UNREACHABLE)),
        ("polling" to "cancel") to cancelled,
        ("polling too late" to "access") to LoginTransition(Granted(TEST_ACCOUNT)),
        ("polling too late" to "no access") to LoginTransition(Expired(server)),
        ("polling too late" to "poll failed") to
            LoginTransition(waiting.copy(startedAt = old, problem = LoginProblem.UNREACHABLE)),
        ("polling too late" to "cancel") to cancelled,

        ("expired" to "start over") to LoginTransition(EnteringUrl(server)),
        ("expired" to "cancel") to cancelled,
        ("granted" to "cancel") to revoked,
        // The user cancelled while the app was asking, and the answer is that access was granted.
        ("cancelled" to "access") to revoked,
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
        val shown = (states.values + events.values.filter { it !is LoginEvent.UrlChanged } + handled.values)
            .joinToString()
        for (secret in listOf("page-token", "poll-token", "alice", "app-password")) {
            assertTrue(secret !in shown, secret)
        }
    }
}
