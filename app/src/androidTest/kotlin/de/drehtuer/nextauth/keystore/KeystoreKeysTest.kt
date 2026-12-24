package de.drehtuer.nextauth.keystore

import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import java.security.KeyStore
import javax.crypto.SecretKey
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The keys in the real Android Keystore. Recognising a fingerprint needs a person and is checked by hand. */
@RunWith(AndroidJUnit4::class)
class KeystoreKeysTest {
    private val pinKey = KeystorePinKey("test-pin")
    private val otherPinKey = KeystorePinKey("test-other-pin")
    private val fingerprintKey = KeystoreFingerprintKey("test-fingerprint")
    private val content = byteArrayOf(1, 2, 3)

    private val accessKey = randomSecret()
    private val pin = QuickUnlockInput.Pin("123456")

    @After
    fun deleteKeys() {
        pinKey.delete()
        otherPinKey.delete()
        fingerprintKey.delete()
    }

    @Test
    fun theSameKeyIsUsedUntilItIsDeleted() {
        assertNull(pinKey.sign(content))
        val signature = pinKey.createAndSign(content)
        assertEquals(32, signature?.size)
        assertContentEquals(signature, pinKey.createAndSign(content))
        assertContentEquals(signature, KeystorePinKey("test-pin").sign(content))
        pinKey.delete()
        assertNull(pinKey.sign(content))
        assertFalse(signature.contentEquals(pinKey.createAndSign(content)))
    }

    @Test
    fun wrongPinsFail() = runBlocking {
        val keys = keys(pinKey)
        val wrapped = wrap(keys)
        for (wrong in listOf("123457", "654321", "1234567")) {
            assertEquals(KeyResult.Failure(KeyFailure.REJECTED), keys.unwrap(wrapped, QuickUnlockInput.Pin(wrong)))
        }
        assertEquals(KeyResult.Success(accessKey), keys.unwrap(wrapped, pin))
    }

    @Test
    fun dataOfAnotherKeyCannotBeRead() = runBlocking {
        val wrapped = wrap(keys(pinKey))
        val others = keys(otherPinKey)
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), others.unwrap(wrapped, pin))
        wrap(others)
        assertEquals(KeyResult.Failure(KeyFailure.REJECTED), others.unwrap(wrapped, pin))
    }

    @Test
    fun theKeysCannotBeRead() {
        pinKey.createAndSign(content)
        assertNull(key("test-pin").encoded)
    }

    @Test
    fun withoutAFingerprintThereIsNoKeyForIt() {
        assumeTrue(canUseFingerprint() == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), fingerprintKey.encryption())
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), fingerprintKey.decryption(ByteArray(12)))
    }

    @Test
    fun aCipherDoesNothingBeforeTheFingerprintWasRecognised() = runBlocking {
        assumeTrue(canUseFingerprint() == BiometricManager.BIOMETRIC_SUCCESS)
        val fingerprint = QuickUnlockInput.Fingerprint
        val withoutPrompt = PhoneQuickUnlockKeys(pinKey, fingerprintKey) { null }
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), withoutPrompt.wrap(accessKey, fingerprint))
        assertIs<KeyResult.Success<*>>(fingerprintKey.decryption(ByteArray(12)))
        assertNull(key("test-fingerprint").encoded)

        withoutPrompt.delete(QuickUnlockMethod.FINGERPRINT)
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), fingerprintKey.decryption(ByteArray(12)))
    }

    private fun keys(key: PinKey) = PhoneQuickUnlockKeys(key, fingerprintKey) { KeyFailure.CANCELLED }

    private suspend fun wrap(keys: PhoneQuickUnlockKeys) =
        assertIs<KeyResult.Success<Ciphertext>>(keys.wrap(accessKey, pin)).value

    private fun key(alias: String) =
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(alias, null) as SecretKey

    private fun canUseFingerprint() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSystemService(BiometricManager::class.java).canAuthenticate(BIOMETRIC_STRONG)
}
