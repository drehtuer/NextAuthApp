package de.drehtuer.nextauth.keystore

import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import javax.crypto.Cipher

/** A key that computes an HMAC on this phone only. */
interface PinKey {
    /** The HMAC-SHA256 of [content]. Creates the key if it is missing. Null if the phone cannot do this now. */
    fun createAndSign(content: ByteArray): ByteArray?

    /** The HMAC-SHA256 of [content], or null if the key is missing or the phone cannot do this now. */
    fun sign(content: ByteArray): ByteArray?

    fun delete()
}

/** An AES-GCM key whose ciphers work only after a fingerprint was recognised for them. */
interface FingerprintKey {
    /** A cipher for encryption. Creates the key if it is missing or was made invalid by a new biometric. */
    fun encryption(): KeyResult<Cipher>

    /** A cipher for decryption of what was encrypted with [nonce]. */
    fun decryption(nonce: ByteArray): KeyResult<Cipher>

    fun delete()
}

/** Asks the user for the fingerprint. */
fun interface FingerprintPrompt {
    /** Returns null when the fingerprint was recognised, so that [cipher] can be used once. */
    suspend fun confirm(cipher: Cipher): KeyFailure?
}
