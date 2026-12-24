package de.drehtuer.nextauth.domain.crypto

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val CIPHER = "AES/GCM/NoPadding"
private const val MAC = "HmacSHA256"
private const val KEY_SIZE = 32
private const val NONCE_SIZE = 12
private const val TAG_BITS = 128

/** Secret data, for example a key. Its text form does not contain it. */
class SecretBytes(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    fun toByteArray(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean = other is SecretBytes && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "SecretBytes(hidden)"
}

/** Encrypted data, which can be stored. */
class Ciphertext(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    fun toByteArray(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean = other is Ciphertext && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "Ciphertext(${bytes.size} bytes)"
}

/** A new random key with 256 bits. */
fun randomSecret(): SecretBytes = SecretBytes(ByteArray(KEY_SIZE).also { SecureRandom().nextBytes(it) })

/** Encrypts [content] with AES-256-GCM. The result starts with the random nonce. */
fun encrypt(content: SecretBytes, key: SecretBytes): Ciphertext {
    val nonce = ByteArray(NONCE_SIZE).also { SecureRandom().nextBytes(it) }
    val encrypted = cipher(Cipher.ENCRYPT_MODE, key, nonce).doFinal(content.toByteArray())
    return Ciphertext(nonce + encrypted)
}

/** The content of [encrypted], or null if it was encrypted with another key or is damaged. */
fun decrypt(encrypted: Ciphertext, key: SecretBytes): SecretBytes? {
    val bytes = encrypted.toByteArray()
    if (bytes.size < NONCE_SIZE) return null
    return try {
        val cipher = cipher(Cipher.DECRYPT_MODE, key, nonce = bytes.copyOf(NONCE_SIZE))
        SecretBytes(cipher.doFinal(bytes, NONCE_SIZE, bytes.size - NONCE_SIZE))
    } catch (_: GeneralSecurityException) {
        null
    }
}

private fun cipher(mode: Int, key: SecretBytes, nonce: ByteArray): Cipher =
    Cipher.getInstance(CIPHER).apply { init(mode, key.toAesKey(), GCMParameterSpec(TAG_BITS, nonce)) }

private fun SecretBytes.toAesKey() = SecretKeySpec(toByteArray(), "AES")

/**
 * Derives a key with 256 bits from [secret] by HKDF with SHA-256 (RFC 5869) without a salt. The keys for different
 * uses, each with its own [context], reveal nothing about each other. The [secret] must not be guessable.
 */
fun deriveKey(secret: SecretBytes, context: String): SecretBytes {
    val extracted = hmac(ByteArray(KEY_SIZE), secret.toByteArray())
    return SecretBytes(hmac(extracted, context.encodeToByteArray() + 1))
}

private fun hmac(key: ByteArray, content: ByteArray): ByteArray =
    Mac.getInstance(MAC).apply { init(SecretKeySpec(key, MAC)) }.doFinal(content)
