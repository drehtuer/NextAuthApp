package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.EtagWait
import de.drehtuer.nextauth.domain.nextcloud.VaultRemote
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Carries out the synchronisation (design.md, D6), one cycle at a time.
 *
 * @param remote the file on the server, or null if the phone has no usable account
 */
class SyncEngine(
    private val remote: () -> VaultRemote?,
    private val store: VaultStore,
    private val records: SyncRecords,
    private val now: () -> Instant,
    time: TimeSource,
    private val dispatcher: CoroutineDispatcher,
) : Synchroniser {
    private val etagWait = EtagWait(time)

    /**
     * Brings the vault of [session] and the file on the server to the same version. If this is cancelled, an upload
     * that has been started is still finished, because it does not need the open vault.
     */
    override suspend fun synchronise(session: VaultSession, request: SyncRequest): SyncOutcome =
        withContext(dispatcher) {
            val remote = remote()
            if (remote == null || records.load() == null) {
                SyncOutcome.SignedOut
            } else {
                SyncCycle(remote, session, request, records, etagWait, now).run()
            }
        }

    /** Whether the vault on the phone is another version than the last synchronised one. Also works while locked. */
    suspend fun hasUnsentChanges(): Boolean = withContext(dispatcher) {
        records.load()?.let { data -> store.file()?.let(FileDigest::of) != data.digest } ?: false
    }
}
