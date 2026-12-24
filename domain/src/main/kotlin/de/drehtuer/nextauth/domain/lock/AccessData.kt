package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes

/**
 * What the phone stores to open the vault without the passphrase. See "Access to the vault" in docs/architecture.adoc.
 *
 * @property wrappedKey the access key, encrypted by the active method. Null after a biometric was added
 * @property secrets for the passphrase, and for a moment also for the new one while it is changed
 */
data class AccessData(
    val method: QuickUnlockMethod,
    val wrappedKey: Ciphertext?,
    val secrets: List<PassphraseSecret>,
    val failedAttempts: Int = 0,
)

/**
 * @property accessKey the access key, encrypted with a key derived from the passphrase hash
 * @property hash the passphrase hash, encrypted with the access key. Null after too many wrong PINs
 */
data class PassphraseSecret(val accessKey: Ciphertext, val hash: Ciphertext?)

/** Stores the [AccessData]. Each save is atomic and on the disk when it returns. */
interface AccessStore {
    /** The stored data, or null if there is none or it cannot be read. */
    fun load(): AccessData?

    /** False if this failed. The data is the one from before then. */
    fun save(data: AccessData): Boolean

    fun delete(): Boolean
}

/** What the user unlocks with, apart from the passphrase. */
sealed interface QuickUnlockInput {
    val method: QuickUnlockMethod

    data object Fingerprint : QuickUnlockInput {
        override val method = QuickUnlockMethod.FINGERPRINT
    }

    data class Pin(val digits: String) : QuickUnlockInput {
        override val method = QuickUnlockMethod.PIN

        override fun toString(): String = "Pin(hidden)"
    }
}

/** The keys in the Android Keystore that encrypt the access key. They cannot leave the phone. */
interface QuickUnlockKeys {
    /** Encrypts [accessKey] so that only the same input decrypts it. Shows the system's prompt for the fingerprint. */
    suspend fun wrap(accessKey: SecretBytes, input: QuickUnlockInput): KeyResult<Ciphertext>

    /** Decrypts an access key. Shows the system's prompt for the fingerprint. */
    suspend fun unwrap(wrappedKey: Ciphertext, input: QuickUnlockInput): KeyResult<SecretBytes>

    /** Deletes the key of [method]. What it encrypted cannot be decrypted any more. */
    fun delete(method: QuickUnlockMethod)
}

sealed interface KeyResult<out T> {
    data class Success<T>(val value: T) : KeyResult<T>

    data class Failure(val reason: KeyFailure) : KeyResult<Nothing>
}

enum class KeyFailure {
    CANCELLED,

    /** The PIN is wrong, or the fingerprint was not recognised. */
    REJECTED,

    /** The phone does not offer this method now, or its key is gone. */
    NOT_AVAILABLE,

    /** A biometric was added on the phone since the key was created. */
    BIOMETRIC_CHANGED,
}
