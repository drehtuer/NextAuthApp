package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.PassphraseRecords
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The outcome of an attempt to unlock without the passphrase. */
sealed interface AccessResult {
    /** One of [hashes] opens the vault. There are two only after a change of the passphrase was interrupted. */
    data class Accepted(val hashes: List<PassphraseHash>) : AccessResult

    data class PinRejected(val remainingAttempts: Int) : AccessResult

    data object FingerprintRejected : AccessResult

    data object BiometricChanged : AccessResult

    data object Cancelled : AccessResult

    /** The phone cannot check the input now. This was no failed attempt. */
    data object NotAvailable : AccessResult

    /** This method is not active, or blocked until the passphrase was entered. */
    data object PassphraseNeeded : AccessResult
}

/**
 * Decides whether a fingerprint or PIN gives access to the vault, and keeps the data for this. A random access key
 * stands between them and the passphrase hash (design.md, D14). The app has a single instance.
 */
class VaultAccess(private val store: AccessStore, private val keys: QuickUnlockKeys) : PassphraseRecords {
    private val mutex = Mutex()

    /** The active method and what is left of it. */
    fun quickUnlock(): QuickUnlock = store.load()?.quickUnlock() ?: QuickUnlock(QuickUnlockMethod.NONE)

    /** Checks [input]. A failed PIN is stored before it is checked, so that ending the app gains no attempt. */
    suspend fun unlock(input: QuickUnlockInput): AccessResult = mutex.withLock {
        val data = store.load()
        val wrappedKey = data?.wrappedKey
        when {
            wrappedKey == null || data.method != input.method || !data.quickUnlock().isUsable ->
                AccessResult.PassphraseNeeded
            !store.save(data.withFailure(input)) -> AccessResult.NotAvailable
            else -> when (val result = keys.unwrap(wrappedKey, input)) {
                is KeyResult.Success -> accept(data, result.value)
                is KeyResult.Failure -> reject(data, result.reason, input)
            }
        }
    }

    /**
     * Makes [input] the active method, or none if it is null, for the vault that [hash] opens. Returns why this failed,
     * or null. After a failure the method before stays active.
     */
    suspend fun choose(input: QuickUnlockInput?, hash: PassphraseHash): KeyFailure? = mutex.withLock {
        val before = store.load()?.method
        val failure = when {
            input != null -> setUp(input, hash)
            store.delete() -> null
            else -> KeyFailure.NOT_AVAILABLE
        }
        if (failure == null && before != null && before != input?.method) keys.delete(before)
        failure
    }

    /**
     * To be called when [hash] has opened the vault. Makes the PIN usable again, and removes what belongs to other
     * passphrases. False if the data could not be saved.
     */
    suspend fun vaultOpened(hash: PassphraseHash): Boolean = mutex.withLock {
        val data = store.load() ?: return@withLock true
        val accessKey = data.findAccessKey(hash)
        if (accessKey == null) {
            // The data belongs to another vault or passphrase, so that it cannot open anything.
            keys.delete(data.method)
            store.delete()
        } else {
            store.save(data.copy(secrets = listOf(secretFor(hash, accessKey)), failedAttempts = 0))
        }
    }

    /** Deletes the data for quick unlock and all its keys. False if this failed. */
    suspend fun delete(): Boolean = mutex.withLock {
        // First the data, so that it never exists without its key.
        store.delete().also { if (it) QuickUnlockMethod.entries.forEach(keys::delete) }
    }

    override suspend fun add(currentHash: PassphraseHash, newHash: PassphraseHash): Boolean = mutex.withLock {
        val data = store.load()
        val accessKey = data?.findAccessKey(currentHash)
        // Without data for the current passphrase, quick unlock does not work for it, so there is nothing to keep.
        accessKey == null ||
            store.save(data.copy(secrets = listOf(secretFor(currentHash, accessKey), secretFor(newHash, accessKey))))
    }

    override suspend fun keepOnly(hash: PassphraseHash) = mutex.withLock {
        val data = store.load()
        // If saving fails, opening the vault the next time deletes the rest.
        data?.findAccessKey(hash)?.let { store.save(data.copy(secrets = listOf(secretFor(hash, it)))) }
        Unit
    }

    private suspend fun setUp(input: QuickUnlockInput, hash: PassphraseHash): KeyFailure? {
        val accessKey = randomSecret()
        return when (val wrapped = keys.wrap(accessKey, input)) {
            is KeyResult.Failure -> wrapped.reason
            is KeyResult.Success -> {
                val data = AccessData(input.method, wrapped.value, listOf(secretFor(hash, accessKey)))
                if (store.save(data)) null else KeyFailure.NOT_AVAILABLE
            }
        }
    }

    private fun accept(data: AccessData, accessKey: SecretBytes): AccessResult {
        store.save(data.copy(failedAttempts = 0))
        val hashes = data.secrets.mapNotNull { secret -> secret.hash?.let { decrypt(it, accessKey) } }
        return when {
            hashes.isEmpty() -> AccessResult.NotAvailable
            else -> AccessResult.Accepted(hashes.map { PassphraseHash(it.toByteArray()) })
        }
    }

    private fun reject(data: AccessData, reason: KeyFailure, input: QuickUnlockInput): AccessResult {
        // Only a wrong PIN counts, so everything else takes the stored attempt back.
        val isWrongPin = reason == KeyFailure.REJECTED && input is QuickUnlockInput.Pin
        if (!isWrongPin) store.save(data)
        return when (reason) {
            KeyFailure.CANCELLED -> AccessResult.Cancelled
            KeyFailure.NOT_AVAILABLE -> AccessResult.NotAvailable
            KeyFailure.BIOMETRIC_CHANGED -> {
                store.save(data.copy(wrappedKey = null))
                AccessResult.BiometricChanged
            }
            KeyFailure.REJECTED -> when {
                isWrongPin -> AccessResult.PinRejected(QuickUnlock.MAX_ATTEMPTS - data.failedAttempts - 1)
                else -> AccessResult.FingerprintRejected
            }
        }
    }
}
