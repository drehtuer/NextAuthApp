package de.drehtuer.nextauth.keystore

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.deriveKey
import de.drehtuer.nextauth.domain.crypto.encrypt
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.Cipher

private const val NONCE_SIZE = 12

/** Encrypts the access key with the keys of this phone. */
class PhoneQuickUnlockKeys(
    private val pinKey: PinKey,
    private val fingerprintKey: FingerprintKey,
    private val prompt: FingerprintPrompt,
) : QuickUnlockKeys {
    override suspend fun wrap(accessKey: SecretBytes, input: QuickUnlockInput): KeyResult<Ciphertext> = when (input) {
        is QuickUnlockInput.Pin -> pinKey.createAndSign(input.toBytes()).ifAvailable {
            KeyResult.Success(encrypt(accessKey, it.toKey()))
        }
        QuickUnlockInput.Fingerprint -> useAfterPrompt(fingerprintKey.encryption()) {
            Ciphertext(it.iv + it.doFinal(accessKey.toByteArray()))
        }
    }

    override suspend fun unwrap(wrappedKey: Ciphertext, input: QuickUnlockInput): KeyResult<SecretBytes> =
        when (input) {
            is QuickUnlockInput.Pin -> pinKey.sign(input.toBytes()).ifAvailable { signature ->
                val accessKey = decrypt(wrappedKey, signature.toKey())
                if (accessKey == null) KeyResult.Failure(KeyFailure.REJECTED) else KeyResult.Success(accessKey)
            }
            QuickUnlockInput.Fingerprint -> {
                val bytes = wrappedKey.toByteArray()
                useAfterPrompt(fingerprintKey.decryption(nonce = bytes.copyOf(NONCE_SIZE))) {
                    SecretBytes(it.doFinal(bytes.drop(NONCE_SIZE).toByteArray()))
                }
            }
        }

    override fun delete(method: QuickUnlockMethod) = when (method) {
        QuickUnlockMethod.PIN -> pinKey.delete()
        QuickUnlockMethod.FINGERPRINT -> fingerprintKey.delete()
        QuickUnlockMethod.NONE -> Unit
    }

    private suspend fun <T> useAfterPrompt(cipher: KeyResult<Cipher>, use: (Cipher) -> T): KeyResult<T> =
        when (cipher) {
            is KeyResult.Failure -> cipher
            is KeyResult.Success -> {
                val failure = prompt.confirm(cipher.value)
                if (failure == null) use(cipher.value, use) else KeyResult.Failure(failure)
            }
        }

    /** The key can stop working after it was given out, for example if a fingerprint is added during the prompt. */
    private fun <T> use(cipher: Cipher, use: (Cipher) -> T): KeyResult<T> = try {
        KeyResult.Success(use(cipher))
    } catch (_: GeneralSecurityException) {
        KeyResult.Failure(KeyFailure.NOT_AVAILABLE)
    } catch (_: ProviderException) {
        KeyResult.Failure(KeyFailure.NOT_AVAILABLE)
    }

    private fun QuickUnlockInput.Pin.toBytes() = digits.encodeToByteArray()

    private fun ByteArray.toKey() = deriveKey(SecretBytes(this), "NextAuth PIN")

    private fun <T> ByteArray?.ifAvailable(use: (ByteArray) -> KeyResult<T>): KeyResult<T> =
        if (this == null) KeyResult.Failure(KeyFailure.NOT_AVAILABLE) else use(this)
}
