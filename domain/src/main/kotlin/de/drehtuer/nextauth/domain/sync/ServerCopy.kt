package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** What Nextcloud has of the vault on this phone. */
enum class ServerCopy {
    /** The phone is not connected with Nextcloud. */
    NONE,

    /** The phone has changes that are not on Nextcloud, or its vault cannot be read. */
    OUTDATED,

    CURRENT,
}

/** Finds out what Nextcloud has, by comparing the vault with the last synchronised version (design.md, D15). */
class ServerCopyCheck(
    private val store: VaultStore,
    private val records: SyncRecords,
    private val dispatcher: CoroutineDispatcher,
) {
    /** Asks no server, and also works while the app is locked. */
    suspend fun check(): ServerCopy = withContext(dispatcher) {
        val data = records.load()
        when {
            data == null -> ServerCopy.NONE
            store.file()?.let(FileDigest::of) == data.digest && data.digest != null -> ServerCopy.CURRENT
            else -> ServerCopy.OUTDATED
        }
    }
}
