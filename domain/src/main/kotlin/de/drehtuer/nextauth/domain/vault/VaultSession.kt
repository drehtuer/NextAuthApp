package de.drehtuer.nextauth.domain.vault

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The outcome of a change to the vault. Unless it is [SAVED], nothing has changed. */
enum class ChangeResult { SAVED, STORAGE_FULL, FAILED, WRONG_PASSPHRASE, LOCKED }

/**
 * The only owner of the open vault and of the hash that opens it, from unlocking until [lock]. Changes run one after
 * the other, each on the result of the one before. A change is finished even if its caller is cancelled, for example
 * because the user left the screen.
 */
class VaultSession(
    vault: Vault,
    hash: PassphraseHash,
    private val store: VaultStore,
    private val records: PassphraseRecords,
) {
    private val mutex = Mutex()
    private val current = MutableStateFlow<Vault?>(vault)

    @Volatile
    private var hash: PassphraseHash? = hash

    /** The vault with all saved changes, or null after locking. */
    val vault: StateFlow<Vault?> = current.asStateFlow()

    /** Applies [edit] to the newest vault and saves the result. It becomes visible only after it was saved. */
    suspend fun change(edit: (Vault) -> Vault): ChangeResult = alone { vault, hash ->
        val changed = edit(vault)
        if (changed == vault) return@alone ChangeResult.SAVED
        val result = store.save(changed, hash)
        // After locking, the current vault is null and stays so.
        if (result == StoreResult.STORED) current.compareAndSet(vault, changed)
        result.toChangeResult()
    }

    /**
     * Replaces the passphrase if [currentHash] is the one of the current passphrase. The stored data for the new one is
     * written before the vault, so that after an interruption the passphrase that opens the vault also finds its data.
     */
    suspend fun changePassphrase(currentHash: PassphraseHash, newHash: PassphraseHash): ChangeResult =
        alone { vault, hash ->
            if (currentHash != hash) return@alone ChangeResult.WRONG_PASSPHRASE
            if (!records.add(currentHash, newHash)) return@alone ChangeResult.FAILED
            val result = store.changePassphrase(vault, newHash)
            if (result == StoreResult.STORED) replaceHash(newHash)
            records.keepOnly(if (result == StoreResult.STORED) newHash else currentHash)
            result.toChangeResult()
        }

    /** Hides the vault at once and ends the session. A save that is already running still finishes. */
    @Synchronized
    fun lock() {
        current.value = null
        hash = null
    }

    @Synchronized
    private fun replaceHash(newHash: PassphraseHash) {
        if (hash != null) hash = newHash
    }

    private suspend fun alone(change: suspend (Vault, PassphraseHash) -> ChangeResult): ChangeResult =
        withContext(NonCancellable) {
            mutex.withLock {
                val vault = current.value
                val hash = hash
                if (vault == null || hash == null) ChangeResult.LOCKED else change(vault, hash)
            }
        }

    private fun StoreResult.toChangeResult() = when (this) {
        StoreResult.STORED -> ChangeResult.SAVED
        StoreResult.STORAGE_FULL -> ChangeResult.STORAGE_FULL
        StoreResult.FAILED -> ChangeResult.FAILED
    }
}
