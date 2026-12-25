package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.sync.SyncEffect.StartCycle
import de.drehtuer.nextauth.domain.sync.SyncEffect.StopCycle
import de.drehtuer.nextauth.domain.sync.SyncState.Failed
import de.drehtuer.nextauth.domain.sync.SyncState.Idle
import de.drehtuer.nextauth.domain.sync.SyncState.NotConnected
import de.drehtuer.nextauth.domain.sync.SyncState.PassphraseNeeded
import de.drehtuer.nextauth.domain.sync.SyncState.RemoteMissing
import de.drehtuer.nextauth.domain.sync.SyncState.SignedOut
import de.drehtuer.nextauth.domain.sync.SyncState.Syncing
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

/** Every pair of state and event. A pair that is not in [handled] has to be ignored. */
class SyncStateMachineTest {
    private val hash = PassphraseHash.of("the new passphrase")

    private val states = mapOf(
        "not connected" to NotConnected,
        "idle" to Idle,
        "syncing" to Syncing(),
        "syncing again" to Syncing(again = true),
        "failed" to Failed(SyncProblem.UNREACHABLE),
        "missing" to RemoteMissing,
        "passphrase" to PassphraseNeeded(rejected = false),
        "signed out" to SignedOut,
    )

    private val events = mapOf(
        "trigger" to SyncEvent.Triggered,
        "done" to SyncEvent.CycleFinished(SyncOutcome.Done),
        "interrupted" to SyncEvent.CycleFinished(SyncOutcome.Interrupted),
        "failure" to SyncEvent.CycleFinished(SyncOutcome.Failed(SyncProblem.DAMAGED_FILE)),
        "gone" to SyncEvent.CycleFinished(SyncOutcome.RemoteMissing),
        "wrong passphrase" to SyncEvent.CycleFinished(SyncOutcome.PassphraseNeeded(rejected = true)),
        "rejected" to SyncEvent.CycleFinished(SyncOutcome.SignedOut),
        "lock" to SyncEvent.Locked,
        "upload again" to SyncEvent.UploadAgain,
        "passphrase" to SyncEvent.PassphraseEntered(hash),
        "connected" to SyncEvent.Connected,
        "disconnected" to SyncEvent.Disconnected,
    )

    private val started = SyncTransition(Syncing(), StartCycle())
    private val disconnected = SyncTransition(NotConnected)
    private val stopped = SyncTransition(NotConnected, StopCycle)

    private val handled = mapOf(
        ("not connected" to "connected") to SyncTransition(Idle),

        ("idle" to "trigger") to started,
        ("idle" to "disconnected") to disconnected,

        ("syncing" to "trigger") to SyncTransition(Syncing(again = true)),
        ("syncing" to "done") to SyncTransition(Idle),
        ("syncing" to "interrupted") to SyncTransition(Idle),
        ("syncing" to "failure") to SyncTransition(Failed(SyncProblem.DAMAGED_FILE)),
        ("syncing" to "gone") to SyncTransition(RemoteMissing),
        ("syncing" to "wrong passphrase") to SyncTransition(PassphraseNeeded(rejected = true)),
        ("syncing" to "rejected") to SyncTransition(SignedOut),
        ("syncing" to "lock") to SyncTransition(Idle, StopCycle),
        ("syncing" to "connected") to started,
        ("syncing" to "disconnected") to stopped,

        ("syncing again" to "done") to started,
        ("syncing again" to "interrupted") to SyncTransition(Idle),
        ("syncing again" to "failure") to started,
        ("syncing again" to "gone") to started,
        ("syncing again" to "wrong passphrase") to started,
        ("syncing again" to "rejected") to SyncTransition(SignedOut),
        ("syncing again" to "lock") to SyncTransition(Idle, StopCycle),
        ("syncing again" to "connected") to started,
        ("syncing again" to "disconnected") to stopped,

        ("failed" to "trigger") to started,
        ("failed" to "disconnected") to disconnected,

        ("missing" to "trigger") to started,
        ("missing" to "upload again") to SyncTransition(Syncing(), StartCycle(SyncRequest(uploadAgain = true))),
        ("missing" to "disconnected") to disconnected,

        ("passphrase" to "trigger") to started,
        ("passphrase" to "passphrase") to SyncTransition(Syncing(), StartCycle(SyncRequest(passphrase = hash))),
        ("passphrase" to "disconnected") to disconnected,

        ("signed out" to "connected") to started,
        ("signed out" to "disconnected") to disconnected,
    )

    @TestFactory
    fun `every event in every state`(): List<DynamicTest> = states.flatMap { (stateName, state) ->
        events.map { (eventName, event) ->
            DynamicTest.dynamicTest("$eventName while $stateName") {
                val expected = handled[stateName to eventName] ?: SyncTransition(state)
                assertEquals(expected, SyncStateMachine.transition(state, event))
            }
        }
    }

    @Test
    fun `the table names only known states and events`() {
        assertTrue(handled.keys.all { (state, event) -> state in states && event in events })
    }
}
