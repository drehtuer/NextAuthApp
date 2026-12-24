package de.drehtuer.nextauth.domain.vault

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The vault as a file on this phone. It runs one operation after the other on [dispatcher], because each of them
 * derives the key, which needs a lot of time and memory. The app has a single instance.
 *
 * @param beforeRestore runs before the previous copy becomes the vault again. If it returns false, this fails
 */
class VaultStore(
    private val codec: VaultCodec,
    private val files: VaultFiles,
    private val dispatcher: CoroutineDispatcher,
    private val beforeRestore: () -> Boolean = { true },
) {
    private val mutex = Mutex()

    /** Whether the vault was damaged, so that the previous copy has to be restored before it can be replaced. */
    private var hasToRestore = false

    /** Opens the vault, or its previous copy if the vault is missing or damaged. */
    suspend fun open(hash: PassphraseHash): DecodeResult = alone {
        fun decode(file: ByteArray?) =
            file?.let { codec.decode(it, hash) } ?: DecodeResult.Failed(DecodeProblem.DAMAGED)
        val result = decode(files.read())
        val previous = if (result.isUnusable()) decode(files.readPrevious()) else result
        hasToRestore = result.isUnusable() && previous is DecodeResult.Opened
        if (previous.isUnusable()) result else previous
    }

    /** Opens a [file] that is not the vault on this phone. */
    suspend fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult = alone { codec.decode(file, hash) }

    /** The encrypted vault as it is stored, or null if it cannot be read. */
    suspend fun file(): ByteArray? = alone { if (restore() == StoreResult.STORED) files.read() else null }

    /** Saves [vault] so that it opens with [hash]. */
    suspend fun save(vault: Vault, hash: PassphraseHash): StoreResult = alone { replace { codec.encode(vault, hash) } }

    /** Saves an encrypted vault, for example from the server, as it is. */
    suspend fun save(file: ByteArray): StoreResult = alone { replace { file } }

    /** Like [save], but also deletes the previous copy, because it still opens with the old passphrase. */
    suspend fun changePassphrase(vault: Vault, newHash: PassphraseHash): StoreResult = alone {
        // If the previous copy cannot be deleted, the next save replaces it.
        replace { codec.encode(vault, newHash) }.also { if (it == StoreResult.STORED) files.deletePrevious() }
    }

    /** Deletes the vault and its previous copy from the phone, after a running save. False if this failed. */
    suspend fun delete(): Boolean = alone { files.delete().also { if (it) hasToRestore = false } }

    private fun replace(file: () -> ByteArray): StoreResult {
        val restored = restore()
        return if (restored == StoreResult.STORED) files.replace(file()) else restored
    }

    private fun restore(): StoreResult = when {
        !hasToRestore -> StoreResult.STORED
        !beforeRestore() -> StoreResult.FAILED
        else -> files.restorePrevious().also { hasToRestore = it != StoreResult.STORED }
    }

    private suspend fun <T> alone(operation: () -> T): T = withContext(dispatcher) { mutex.withLock { operation() } }
}

private fun DecodeResult.isUnusable() =
    this is DecodeResult.Failed && (problem == DecodeProblem.DAMAGED || problem == DecodeProblem.UNKNOWN_FORMAT)
