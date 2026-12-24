package de.drehtuer.nextauth.keystore

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val PROVIDER = "AndroidKeyStore"
private const val KEY_BITS = 256
private const val TAG_BITS = 128
private const val CIPHER = "AES/GCM/NoPadding"

/** The key for the PIN in the Android Keystore. It never leaves the phone, so a PIN can be guessed only there. */
class KeystorePinKey(private val alias: String = "pin") : PinKey {
    override fun createAndSign(content: ByteArray): ByteArray? = orNull { sign(loadKey(alias) ?: create(), content) }

    override fun sign(content: ByteArray): ByteArray? = orNull { loadKey(alias)?.let { sign(it, content) } }

    override fun delete() = deleteKey(alias)

    private fun sign(key: SecretKey, content: ByteArray): ByteArray =
        Mac.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256).apply { init(key) }.doFinal(content)

    private fun create(): SecretKey = generateKey(
        KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
        KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN).setKeySize(KEY_BITS).build(),
    )

    private fun <T> orNull(action: () -> T): T? = try {
        action()
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        null
    }
}

/**
 * The key for the fingerprint in the Android Keystore. The hardware asks for a strong biometric for each use, and makes
 * the key invalid when a biometric is added.
 */
class KeystoreFingerprintKey(private val alias: String = "fingerprint") : FingerprintKey {
    override fun encryption(): KeyResult<Cipher> {
        val existing = cipher { it.init(Cipher.ENCRYPT_MODE, loadKey(alias) ?: create()) }
        val isInvalid = existing == KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED)
        return if (isInvalid) cipher { it.init(Cipher.ENCRYPT_MODE, create()) } else existing
    }

    override fun decryption(nonce: ByteArray): KeyResult<Cipher> {
        val parameters = GCMParameterSpec(TAG_BITS, nonce)
        return cipher { it.init(Cipher.DECRYPT_MODE, loadKey(alias) ?: throw GeneralSecurityException(), parameters) }
    }

    override fun delete() = deleteKey(alias)

    /** Replaces an existing key. Fails if no strong biometric is enrolled. */
    private fun create(): SecretKey {
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val parameters = KeyGenParameterSpec.Builder(alias, purposes)
            .setKeySize(KEY_BITS)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        return generateKey(KeyProperties.KEY_ALGORITHM_AES, parameters)
    }

    private fun cipher(init: (Cipher) -> Unit): KeyResult<Cipher> = try {
        KeyResult.Success(Cipher.getInstance(CIPHER).also(init))
    } catch (_: KeyPermanentlyInvalidatedException) {
        KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED)
    } catch (_: GeneralSecurityException) {
        KeyResult.Failure(KeyFailure.NOT_AVAILABLE)
    } catch (_: ProviderException) {
        KeyResult.Failure(KeyFailure.NOT_AVAILABLE)
    }
}

private fun keyStore() = KeyStore.getInstance(PROVIDER).apply { load(null) }

private fun loadKey(alias: String) = keyStore().getKey(alias, null) as SecretKey?

private fun generateKey(algorithm: String, parameters: KeyGenParameterSpec): SecretKey =
    KeyGenerator.getInstance(algorithm, PROVIDER).apply { init(parameters) }.generateKey()

private fun deleteKey(alias: String) = try {
    keyStore().deleteEntry(alias)
} catch (_: GeneralSecurityException) {
    // Without the data that it encrypted, a key that remains is of no use to anyone.
}
