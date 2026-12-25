package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.nextcloud.Nextcloud
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What is around everything that has to do with Nextcloud.
 *
 * @property scope for what goes on without a screen. It is never cancelled
 * @property dispatcher for what accesses the storage or the network
 */
class Surroundings(
    val scope: CoroutineScope,
    val dispatcher: CoroutineDispatcher,
    val now: () -> Instant,
    val time: TimeSource,
)

/** Creates and connects everything that has to do with the user's Nextcloud. Each exists once in the process. */
class NextcloudParts(
    private val phone: PhoneStorage,
    records: SyncRecords,
    private val nextcloud: Nextcloud,
    private val around: Surroundings,
) {
    private fun remote() = phone.credentials.load()?.let { account ->
        phone.sync.load()?.let { nextcloud.vault(account, it.path) }
    }

    val sync = SyncController(
        SyncEngine(::remote, records, around.now, around.time, around.dispatcher),
        around.scope,
        isConnected = phone.credentials.name() != null,
    )
    val connection = NextcloudConnection(phone, nextcloud.logins, sync, around.dispatcher)

    /** Follows the [lock], which needs the [connection] for removing the vault. Returns the holder of the login. */
    fun follow(lock: LockController): Logins {
        val connector = VaultConnector(
            nextcloud::vault,
            phone,
            lock.session::value,
            around.now,
            around.time,
            around.dispatcher,
        )
        around.scope.launch { connection.follow(lock.session) }
        return Logins(nextcloud.logins, connector, connection, lock, around.now, around.scope)
    }
}
