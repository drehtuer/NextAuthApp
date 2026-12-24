package de.drehtuer.nextauth.keystore

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.CipherSpi
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PhoneQuickUnlockKeysTest {
    private val pinKey = FakePinKey()
    private val fingerprintKey = FakeFingerprintKey()
    private var answer: KeyFailure? = null
    private val keys = PhoneQuickUnlockKeys(pinKey, fingerprintKey) { answer }

    private val accessKey = randomSecret()
    private val pin = QuickUnlockInput.Pin("123456")
    private val fingerprint = QuickUnlockInput.Fingerprint

    @Test
    fun `only the same PIN gives the access key back`() = runTest {
        val wrapped = wrap(pin)
        assertEquals(KeyResult.Success(accessKey), keys.unwrap(wrapped, pin))
        assertEquals(KeyResult.Failure(KeyFailure.REJECTED), keys.unwrap(wrapped, QuickUnlockInput.Pin("123457")))
    }

    @Test
    fun `the PIN alone is not enough without the key of the phone`() = runTest {
        val wrapped = wrap(pin)
        keys.delete(QuickUnlockMethod.PIN)
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), keys.unwrap(wrapped, pin))
        wrap(pin)
        assertEquals(KeyResult.Failure(KeyFailure.REJECTED), keys.unwrap(wrapped, pin))
    }

    @Test
    fun `without the Keystore no PIN can be set up`() = runTest {
        pinKey.isAvailable = false
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), keys.wrap(accessKey, pin))
    }

    @Test
    fun `a recognised fingerprint gives the access key back`() = runTest {
        assertEquals(KeyResult.Success(accessKey), keys.unwrap(wrap(fingerprint), fingerprint))
    }

    @Test
    fun `the answer of the prompt is passed on`() = runTest {
        val wrapped = wrap(fingerprint)
        for (failure in KeyFailure.entries) {
            answer = failure
            assertEquals(KeyResult.Failure(failure), keys.unwrap(wrapped, fingerprint))
            assertEquals(KeyResult.Failure(failure), keys.wrap(accessKey, fingerprint))
        }
    }

    @Test
    fun `without a usable key there is no prompt`() = runTest {
        val wrapped = wrap(fingerprint)
        answer = KeyFailure.CANCELLED
        fingerprintKey.failure = KeyFailure.BIOMETRIC_CHANGED
        assertEquals(KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED), keys.unwrap(wrapped, fingerprint))
        assertEquals(KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED), keys.wrap(accessKey, fingerprint))
    }

    @Test
    fun `data of another key and incomplete data are not decrypted`() = runTest {
        val wrapped = wrap(fingerprint)
        keys.delete(QuickUnlockMethod.FINGERPRINT)
        wrap(fingerprint)
        for (data in listOf(wrapped, Ciphertext(ByteArray(3)))) {
            assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), keys.unwrap(data, fingerprint))
        }
    }

    @Test
    fun `a key that fails after the prompt is not available`() = runTest {
        val provider = Cipher.getInstance("AES/GCM/NoPadding").provider
        val broken = object : Cipher(BrokenCipher(), provider, "broken") {}
        fingerprintKey.cipher = broken.apply { init(Cipher.ENCRYPT_MODE, aesKey()) }
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), keys.wrap(accessKey, fingerprint))
    }

    @Test
    fun `each method deletes only its own key`() {
        keys.delete(QuickUnlockMethod.NONE)
        assertEquals(listOf(0, 0), listOf(pinKey.deletions, fingerprintKey.deletions))
        keys.delete(QuickUnlockMethod.PIN)
        assertEquals(listOf(1, 0), listOf(pinKey.deletions, fingerprintKey.deletions))
        keys.delete(QuickUnlockMethod.FINGERPRINT)
        assertEquals(listOf(1, 1), listOf(pinKey.deletions, fingerprintKey.deletions))
        assertNull(pinKey.sign(ByteArray(1)))
    }

    private suspend fun wrap(input: QuickUnlockInput) =
        assertIs<KeyResult.Success<Ciphertext>>(keys.wrap(accessKey, input)).value

    private class FakePinKey : PinKey {
        private var key: SecretKey? = null
        var isAvailable = true
        var deletions = 0

        override fun createAndSign(content: ByteArray): ByteArray? {
            key = key ?: KeyGenerator.getInstance("HmacSHA256").generateKey()
            return sign(content)
        }

        override fun sign(content: ByteArray) = key?.takeIf { isAvailable }?.let { key ->
            Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(content)
        }

        override fun delete() {
            key = null
            deletions++
        }
    }

    private class FakeFingerprintKey : FingerprintKey {
        private var key = aesKey()
        var failure: KeyFailure? = null
        var cipher: Cipher? = null
        var deletions = 0

        override fun encryption() = result { cipher ?: aes().apply { init(Cipher.ENCRYPT_MODE, key) } }

        override fun decryption(nonce: ByteArray) =
            result { aes().apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce)) } }

        override fun delete() {
            key = aesKey()
            deletions++
        }

        private fun result(cipher: () -> Cipher) = failure?.let { KeyResult.Failure(it) } ?: KeyResult.Success(cipher())

        private fun aes() = Cipher.getInstance("AES/GCM/NoPadding")
    }
}

private fun aesKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

/** Fails like a Keystore cipher whose key became invalid. */
private class BrokenCipher : CipherSpi() {
    override fun engineSetMode(mode: String?) = Unit

    override fun engineSetPadding(padding: String?) = Unit

    override fun engineGetBlockSize() = 16

    override fun engineGetOutputSize(inputLength: Int) = inputLength

    override fun engineGetIV() = ByteArray(12)

    override fun engineGetParameters() = null

    override fun engineInit(mode: Int, key: java.security.Key?, random: java.security.SecureRandom?) = Unit

    override fun engineInit(
        mode: Int,
        key: java.security.Key?,
        parameters: java.security.spec.AlgorithmParameterSpec?,
        random: java.security.SecureRandom?,
    ) = Unit

    override fun engineInit(
        mode: Int,
        key: java.security.Key?,
        parameters: java.security.AlgorithmParameters?,
        random: java.security.SecureRandom?,
    ) = Unit

    override fun engineUpdate(input: ByteArray?, offset: Int, length: Int) = ByteArray(0)

    override fun engineUpdate(input: ByteArray?, offset: Int, length: Int, output: ByteArray?, outputOffset: Int) = 0

    override fun engineDoFinal(input: ByteArray?, offset: Int, length: Int) = throw ProviderException()

    override fun engineDoFinal(input: ByteArray?, offset: Int, length: Int, output: ByteArray?, outputOffset: Int) =
        throw ProviderException()
}
