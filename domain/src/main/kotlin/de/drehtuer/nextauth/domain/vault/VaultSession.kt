package de.drehtuer.nextauth.domain.vault

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The outcome of a change to the vault. Unless it is [SAVED], nothing has changed. */
enum class ChangeResult { SAVED, STORAGE_FULL, FAILED, WRONG_PASSPHRASE, USED_BEFORE, LOCKED }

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

    private val editCount = MutableStateFlow(0)

    /** The vault with all saved changes, or null after locking. */
    val vault: StateFlow<Vault?> = current.asStateFlow()

    /** Counts the saved changes that did not come from synchronisation. */
    val edits: StateFlow<Int> = editCount.asStateFlow()

    /** The hash that opens the vault, or null after locking. */
    internal val currentHash: PassphraseHash? get() = hash

    /** Applies [edit] to the newest vault and saves the result. It becomes visible only after it was saved. */
    suspend fun change(edit: (Vault) -> Vault): ChangeResult = alone { vault, hash ->
        val changed = edit(vault)
        if (changed == vault) return@alone ChangeResult.SAVED
        val result = store.save(changed, hash)
        // After locking, the current vault is null and stays so.
        if (result == StoreResult.STORED) current.compareAndSet(vault, changed)
        result.toChangeResult().also(::countEdit)
    }

    /**
     * Replaces the passphrase if [currentHash] is the one of the current passphrase. The stored data for the new one is
     * written before the vault, so that after an interruption the passphrase that opens the vault also finds its data.
     * A passphrase from before is refused: other phones take a file with it for an old version.
     */
    suspend fun changePassphrase(currentHash: PassphraseHash, newHash: PassphraseHash): ChangeResult =
        alone { vault, hash ->
            if (currentHash != hash) return@alone ChangeResult.WRONG_PASSPHRASE
            if (records.wasUsed(hash, newHash)) return@alone ChangeResult.USED_BEFORE
            replacePassphrase(vault, hash, newHash).also(::countEdit)
        }

    /** Opens a [file] that is not the vault on this phone. */
    internal suspend fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult = store.decode(file, hash)

    /**
     * Takes in the version on the server by merging it. If this phone knows nothing that the other one does not, its
     * file is stored as it is, unless it has an old format. It is merged even if this phone has no unsent changes,
     * because somebody can have put back an old version, which must not take away what was added since.
     */
    internal suspend fun receive(received: ReceivedVault): ChangeResult = alone { vault, hash ->
        if (store.file() == null) return@alone ChangeResult.FAILED
        val merged = merge(server = received.vault, phone = vault)
        val isSameContent = received.hash == hash && merged == received.vault
        val takesHash = received.hash != hash && received.isNewPassphrase
        val result = when {
            // Without the passphrase of this phone's vault, the file cannot be stored as it is.
            isSameContent && !received.isOldFormat -> store.save(received.file).toChangeResult()
            takesHash -> replacePassphrase(merged, hash, received.hash)
            merged == vault -> ChangeResult.SAVED
            else -> store.save(merged, hash).toChangeResult()
        }
        if (result == ChangeResult.SAVED) current.compareAndSet(vault, merged)
        result
    }

    /**
     * Runs [read] with the stored file while nothing can change it. Null if the vault is locked or the file cannot be
     * read.
     */
    internal suspend fun <T : Any> withFile(read: (ByteArray) -> T?): T? {
        var content: T? = null
        alone { _, _ ->
            content = store.file()?.let(read)
            ChangeResult.SAVED
        }
        return content
    }

    /** Hides the vault at once and ends the session. A save that is already running still finishes. */
    @Synchronized
    fun lock() {
        current.value = null
        hash = null
    }

    private suspend fun replacePassphrase(vault: Vault, hash: PassphraseHash, newHash: PassphraseHash): ChangeResult {
        if (!records.add(hash, newHash)) return ChangeResult.FAILED
        val result = store.changePassphrase(vault, newHash)
        if (result == StoreResult.STORED) replaceHash(newHash)
        records.keepOnly(if (result == StoreResult.STORED) newHash else hash)
        return result.toChangeResult()
    }

    private fun countEdit(result: ChangeResult) {
        if (result == ChangeResult.SAVED) editCount.update { it + 1 }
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
}

/**
 * The version of another device.
 *
 * @property isNewPassphrase whether the user has entered its passphrase, so that this phone takes it over
 * @property isOldFormat whether the file is older than KDBX 4
 */
internal class ReceivedVault(
    val file: ByteArray,
    val vault: Vault,
    val hash: PassphraseHash,
    val isNewPassphrase: Boolean,
    val isOldFormat: Boolean = false,
)

private fun StoreResult.toChangeResult() = when (this) {
    StoreResult.STORED -> ChangeResult.SAVED
    StoreResult.STORAGE_FULL -> ChangeResult.STORAGE_FULL
    StoreResult.FAILED -> ChangeResult.FAILED
}
