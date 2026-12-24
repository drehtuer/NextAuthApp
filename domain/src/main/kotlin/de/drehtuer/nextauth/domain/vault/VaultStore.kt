package de.drehtuer.nextauth.domain.vault

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The vault as a file on this phone. It runs one operation after the other on [dispatcher], because each of them
 * derives the key, which needs a lot of time and memory. The app has a single instance.
 */
class VaultStore(
    private val codec: VaultCodec,
    private val files: VaultFiles,
    private val dispatcher: CoroutineDispatcher,
) {
    private val mutex = Mutex()

    /** Whether the vault was damaged, so that the previous copy has to be restored before it can be replaced. */
    private var hasToRestore = false

    /** Opens the vault, or its previous copy if the vault is missing or damaged. */
    suspend fun open(hash: PassphraseHash): DecodeResult = alone {
        val result = decode(files.read(), hash)
        val previous = if (result.isUnusable()) decode(files.readPrevious(), hash) else result
        hasToRestore = result.isUnusable() && previous is DecodeResult.Opened
        if (previous.isUnusable()) result else previous
    }

    /** Saves [vault] so that it opens with [hash]. */
    suspend fun save(vault: Vault, hash: PassphraseHash): StoreResult = alone { replace(vault, hash) }

    /** Like [save], but also deletes the previous copy, because it still opens with the old passphrase. */
    suspend fun changePassphrase(vault: Vault, newHash: PassphraseHash): StoreResult = alone {
        // If the previous copy cannot be deleted, the next save replaces it.
        replace(vault, newHash).also { if (it == StoreResult.STORED) files.deletePrevious() }
    }

    /** Deletes the vault and its previous copy from the phone, after a running save. False if this failed. */
    suspend fun delete(): Boolean = alone { files.delete() }

    private fun replace(vault: Vault, hash: PassphraseHash): StoreResult {
        if (hasToRestore) {
            val restored = files.restorePrevious()
            if (restored != StoreResult.STORED) return restored
            hasToRestore = false
        }
        return files.replace(codec.encode(vault, hash))
    }

    private fun decode(file: ByteArray?, hash: PassphraseHash): DecodeResult =
        if (file == null) DecodeResult.Failed(DecodeProblem.DAMAGED) else codec.decode(file, hash)

    private fun DecodeResult.isUnusable() =
        this is DecodeResult.Failed && (problem == DecodeProblem.DAMAGED || problem == DecodeProblem.UNKNOWN_FORMAT)

    private suspend fun <T> alone(operation: () -> T): T = withContext(dispatcher) { mutex.withLock { operation() } }
}
