package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Data on the phone that belongs to the vault, such as the settings or the connection to Nextcloud. */
fun interface RemovableData {
    /** False if this failed. */
    suspend fun remove(): Boolean
}

/**
 * Removes the vault and everything that belongs to it from this phone (design.md, D19). The vault on the server and
 * exported copies are not touched.
 */
class VaultRemoval(
    private val store: VaultStore,
    private val access: VaultAccess,
    private val otherData: List<RemovableData>,
) {
    /**
     * False if something could not be removed. The vault is removed last. So after a failure or interruption it is
     * still there and opens with its passphrase, and the removal can be repeated.
     */
    suspend fun remove(): Boolean = withContext(NonCancellable) {
        otherData.all { it.remove() } && access.delete() && store.delete()
    }
}
