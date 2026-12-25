package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.vault.PassphraseHash

/** See "Synchronisation" in docs/architecture.adoc. */
sealed interface SyncState {
    data object NotConnected : SyncState

    data object Idle : SyncState

    /** @property again whether one more cycle follows, because something has changed since this one started */
    data class Syncing(val again: Boolean = false) : SyncState

    data class Failed(val problem: SyncProblem) : SyncState

    /** The file that was synchronised before is gone from the server. */
    data object RemoteMissing : SyncState

    /** The passphrase was changed on another device. It is [rejected] if the entered one was wrong. */
    data class PassphraseNeeded(val rejected: Boolean) : SyncState

    /** The server does not accept the app password any more. */
    data object SignedOut : SyncState
}

enum class SyncProblem {
    UNREACHABLE,
    UNTRUSTED_CERTIFICATE,

    /** Other devices were uploading or changing the file all the time. */
    BUSY,
    SERVER_STORAGE_FULL,
    SERVER_ERROR,

    /** Something else is at the path on the server. */
    NOT_A_VAULT,
    DAMAGED_FILE,
    TOO_MUCH_MEMORY,
    TOO_SLOW,
    PHONE_STORAGE_FULL,
    PHONE_STORAGE_FAILED,
}

/**
 * What the user has decided for a cycle.
 *
 * @property uploadAgain whether to upload the vault if the file is gone from the server
 * @property passphrase the hash of the new passphrase, if it was changed on another device
 */
data class SyncRequest(val uploadAgain: Boolean = false, val passphrase: PassphraseHash? = null)

/** How a cycle ended. */
sealed interface SyncOutcome {
    data object Done : SyncOutcome

    /** The app was locked. */
    data object Interrupted : SyncOutcome

    data class Failed(val problem: SyncProblem) : SyncOutcome

    data object RemoteMissing : SyncOutcome

    data class PassphraseNeeded(val rejected: Boolean) : SyncOutcome

    data object SignedOut : SyncOutcome
}

sealed interface SyncEvent {
    /** An unlock, a stored change that did not come from synchronisation, or the user's request. */
    data object Triggered : SyncEvent

    data class CycleFinished(val outcome: SyncOutcome) : SyncEvent

    data object Locked : SyncEvent

    data object UploadAgain : SyncEvent

    data class PassphraseEntered(val hash: PassphraseHash) : SyncEvent

    /** Also after signing in again. */
    data object Connected : SyncEvent

    /** Or the vault was removed from this phone. */
    data object Disconnected : SyncEvent
}

sealed interface SyncEffect {
    data class StartCycle(val request: SyncRequest = SyncRequest()) : SyncEffect

    data object StopCycle : SyncEffect
}

data class SyncTransition(val state: SyncState, val effect: SyncEffect? = null)

object SyncStateMachine {
    /** The state after [event], and what to do. Events that do not fit the state are ignored. */
    fun transition(state: SyncState, event: SyncEvent): SyncTransition = when {
        state == SyncState.NotConnected -> if (event == SyncEvent.Connected) SyncTransition(SyncState.Idle) else null
        event == SyncEvent.Disconnected ->
            SyncTransition(SyncState.NotConnected, SyncEffect.StopCycle.takeIf { state is SyncState.Syncing })
        state is SyncState.Syncing -> whileSyncing(state, event)
        else -> request(state, event)?.let { SyncTransition(SyncState.Syncing(), SyncEffect.StartCycle(it)) }
    } ?: SyncTransition(state)

    /** The request for a cycle that [event] starts, or null if it starts none. */
    private fun request(state: SyncState, event: SyncEvent): SyncRequest? = when (event) {
        SyncEvent.Triggered -> SyncRequest().takeIf { state != SyncState.SignedOut }
        SyncEvent.Connected -> SyncRequest().takeIf { state == SyncState.SignedOut }
        SyncEvent.UploadAgain -> SyncRequest(uploadAgain = true).takeIf { state == SyncState.RemoteMissing }
        is SyncEvent.PassphraseEntered ->
            SyncRequest(passphrase = event.hash).takeIf { state is SyncState.PassphraseNeeded }
        else -> null
    }

    private fun whileSyncing(state: SyncState.Syncing, event: SyncEvent): SyncTransition? = when (event) {
        SyncEvent.Triggered -> SyncTransition(state.copy(again = true))
        SyncEvent.Locked -> SyncTransition(SyncState.Idle, SyncEffect.StopCycle)
        // The running cycle may still have the account from before. The next one waits for it.
        SyncEvent.Connected -> SyncTransition(SyncState.Syncing(), SyncEffect.StartCycle())
        is SyncEvent.CycleFinished -> {
            val next = event.outcome.toState()
            val isLocked = event.outcome == SyncOutcome.Interrupted
            if (state.again && !isLocked) transition(next, SyncEvent.Triggered) else SyncTransition(next)
        }
        else -> null
    }

    private fun SyncOutcome.toState(): SyncState = when (this) {
        SyncOutcome.Done, SyncOutcome.Interrupted -> SyncState.Idle
        is SyncOutcome.Failed -> SyncState.Failed(problem)
        SyncOutcome.RemoteMissing -> SyncState.RemoteMissing
        is SyncOutcome.PassphraseNeeded -> SyncState.PassphraseNeeded(rejected)
        SyncOutcome.SignedOut -> SyncState.SignedOut
    }
}
