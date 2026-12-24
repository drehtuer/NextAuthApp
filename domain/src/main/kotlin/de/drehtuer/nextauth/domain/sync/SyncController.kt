package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** What the controller needs of the [SyncEngine]. */
fun interface Synchroniser {
    suspend fun synchronise(session: VaultSession, request: SyncRequest): SyncOutcome
}

/**
 * Runs the [SyncStateMachine] and the cycles, one after the other. It belongs to the process, and follows the open
 * vault by itself after [unlocked]. All functions can be called on every thread.
 */
class SyncController(private val engine: Synchroniser, private val scope: CoroutineScope, isConnected: Boolean) {
    private val current = MutableStateFlow(if (isConnected) SyncState.Idle else SyncState.NotConnected)
    private var session: VaultSession? = null
    private var watcher: Job? = null
    private var cycle: Job? = null

    val state: StateFlow<SyncState> = current.asStateFlow()

    /** Synchronises now, after each change of the vault in [session], and until it is locked. */
    @Synchronized
    fun unlocked(session: VaultSession) {
        // The session before is locked, but its watcher may not have noticed this yet.
        watcher?.cancel()
        dispatch(SyncEvent.Locked)
        this.session = session
        val editsBefore = session.edits.value
        watcher = scope.launch {
            val edits = launch {
                session.edits.collect {
                    if (it !=
                        editsBefore
                    ) {
                        dispatch(session, SyncEvent.Triggered)
                    }
                }
            }
            session.vault.first { it == null }
            edits.cancel()
            dispatch(session, SyncEvent.Locked)
        }
        dispatch(SyncEvent.Triggered)
    }

    /** The user wants to synchronise. */
    fun synchronise() = dispatch(SyncEvent.Triggered)

    fun uploadAgain() = dispatch(SyncEvent.UploadAgain)

    /** The user has entered the passphrase that was changed on another device. */
    fun enterPassphrase(hash: PassphraseHash) = dispatch(SyncEvent.PassphraseEntered(hash))

    /** The account and the [SyncData] were stored, for the first time or after signing in again. */
    fun connected() = dispatch(SyncEvent.Connected)

    /** Stops synchronising. Afterwards no cycle runs any more, so that the account and the data can be deleted. */
    suspend fun disconnect() {
        dispatch(SyncEvent.Disconnected)
        synchronized(this) { cycle }?.join()
    }

    @Synchronized
    private fun dispatch(session: VaultSession, event: SyncEvent) {
        if (session === this.session) dispatch(event)
    }

    @Synchronized
    private fun dispatch(event: SyncEvent) {
        val transition = SyncStateMachine.transition(current.value, event)
        current.value = transition.state
        when (val effect = transition.effect) {
            is SyncEffect.StartCycle -> start(effect.request)
            SyncEffect.StopCycle -> cycle?.cancel()
            null -> Unit
        }
    }

    private fun start(request: SyncRequest) {
        val session = session
        val before = cycle
        val next = scope.launch(start = CoroutineStart.LAZY) {
            // An upload of the cycle before may still be running after it was stopped.
            before?.join()
            val outcome = session?.let { engine.synchronise(it, request) } ?: SyncOutcome.Interrupted
            finished(coroutineContext.job, outcome)
        }
        cycle = next
        next.start()
    }

    @Synchronized
    private fun finished(job: Job, outcome: SyncOutcome) {
        if (job === cycle && !job.isCancelled) dispatch(SyncEvent.CycleFinished(outcome))
    }
}
