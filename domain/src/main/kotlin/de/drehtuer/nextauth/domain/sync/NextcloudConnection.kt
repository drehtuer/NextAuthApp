package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.nextcloud.LoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.PreviousConnection
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.revokeInTime
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.changesSince
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext

/**
 * What the user can know about the synchronisation. Only the [state] is known without a connection.
 *
 * @property lastSuccess when both sides had the same vault for the last time
 * @property waitingChanges how many changes on this phone are not on the server yet
 */
data class SyncStatus(
    val state: SyncState,
    val account: AccountName? = null,
    val path: RemotePath? = null,
    val lastSuccess: Instant? = null,
    val waitingChanges: Int = 0,
)

/** What the server may still accept although this phone no longer uses it, because it could not be revoked. */
enum class LeftAccess {
    /** The app password of the connection that the user has ended. */
    CONNECTION,

    /** That of a login that the user has cancelled. */
    LOGIN,
}

/** The connection of this phone with the user's Nextcloud, from the login until the user disconnects. */
class NextcloudConnection(
    private val phone: PhoneStorage,
    private val service: LoginFlowService,
    private val sync: SyncController,
    private val dispatcher: CoroutineDispatcher,
) {
    private val serverCopy = ServerCopyCheck(phone.vault, SyncRecords(phone.sync), dispatcher)
    private val current = MutableStateFlow(SyncStatus(sync.state.value))
    private val accessLeft = MutableStateFlow<LeftAccess?>(null)

    /** Follows the open vault. While the app is locked, it stays as it was. */
    val status: StateFlow<SyncStatus> = current.asStateFlow()

    /** Until the app ends or is connected again. */
    val leftAccess: StateFlow<LeftAccess?> = accessLeft.asStateFlow()

    /** Synchronises each open vault of the [sessions], and keeps the [status] up to date. It never returns. */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun follow(sessions: Flow<VaultSession?>) = sessions.collectLatest { session ->
        if (session == null) return@collectLatest
        sync.unlocked(session)
        combine(sync.state, session.vault.filterNotNull(), session.edits) { state, vault, _ -> read(state, vault) }
            .collect { current.value = it }
    }

    private suspend fun read(state: SyncState, vault: Vault): SyncStatus = withContext(dispatcher) {
        if (state == SyncState.NotConnected) return@withContext SyncStatus(state)
        val data = phone.sync.load()
        val waiting = when (serverCopy.check()) {
            // Not every change can be found again, such as another passphrase.
            ServerCopy.OUTDATED -> vault.changesSince(data?.lastSuccess ?: Instant.DISTANT_PAST).coerceAtLeast(1)
            else -> 0
        }
        SyncStatus(state, phone.credentials.name(), data?.path, data?.lastSuccess, waiting)
    }

    /** The connection that the user renews by signing in again, or null if there is none. */
    fun previous(): PreviousConnection? {
        val name = phone.credentials.name()
        val path = phone.sync.load()?.path
        return if (name == null || path == null) null else PreviousConnection(name.serverUrl, name.loginName, path)
    }

    /** The account was stored, for the first time or after signing in again. */
    internal fun connected() {
        accessLeft.value = null
        sync.connected()
    }

    /** The app password of a login that was cancelled could not be revoked. */
    internal fun loginLeft() {
        accessLeft.value = LeftAccess.LOGIN
    }

    /**
     * Ends the connection and revokes the app password. The vault stays on both sides. If the server is not reachable,
     * the phone is disconnected nevertheless. False if something could not be deleted, and then it can be repeated.
     */
    suspend fun disconnect(): Boolean = withContext(NonCancellable + dispatcher) {
        val isConnected = phone.credentials.name() != null
        sync.disconnect()
        // First, because after an interruption nobody would know about the password any more.
        val isRevoked = !isConnected || phone.credentials.load()?.let { service.revokeInTime(it) } ?: false
        val isForgotten = phone.credentials.delete()
        if (isForgotten && !isRevoked) accessLeft.value = LeftAccess.CONNECTION
        if (!isForgotten && isConnected) sync.connected()
        isForgotten && phone.sync.delete()
    }
}
