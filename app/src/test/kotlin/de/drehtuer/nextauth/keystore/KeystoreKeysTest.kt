package de.drehtuer.nextauth.keystore

import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.Cipher
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How the keys deal with what the Keystore answers. The instrumented test of this name uses the real one. */
@RunWith(RobolectricTestRunner::class)
class KeystoreKeysTest {
    @get:Rule
    val keystore = SimulatedKeystore()

    private val pin = KeystorePinKey()
    private val fingerprint = KeystoreFingerprintKey()
    private val credentials = KeystoreSecretCipher()
    private val content = "content".encodeToByteArray()
    private val secret = SecretBytes(content)
    private val problems = listOf(KeyStoreException(), ProviderException())

    private fun KeyResult<Cipher>.cipher() = assertIs<KeyResult.Success<Cipher>>(this).value

    @Test
    fun `the PIN key is created once and signs the same content alike`() {
        assertNull(pin.sign(content))
        val signature = assertNotNull(pin.createAndSign(content))
        assertContentEquals(signature, pin.sign(content))
        assertContentEquals(signature, pin.createAndSign(content))
        assertTrue(keystore.parameters.getValue("pin").isUnlockedDeviceRequired)
        pin.delete()
        assertNull(pin.sign(content))
    }

    @Test
    fun `the fingerprint key needs a strong biometric for each use`() {
        val encryption = fingerprint.encryption().cipher()
        val encrypted = encryption.doFinal(content)
        assertContentEquals(content, fingerprint.decryption(encryption.iv).cipher().doFinal(encrypted))
        val parameters = keystore.parameters.getValue("fingerprint")
        assertTrue(parameters.isUserAuthenticationRequired)
        assertTrue(parameters.isInvalidatedByBiometricEnrollment)
        assertEquals(KeyProperties.AUTH_BIOMETRIC_STRONG, parameters.userAuthenticationType)
        assertEquals(0, parameters.userAuthenticationValidityDurationSeconds)
        fingerprint.delete()
        assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), fingerprint.decryption(encryption.iv))
    }

    @Test
    fun `after a new biometric only a new fingerprint key works`() {
        val nonce = fingerprint.encryption().cipher().iv
        val old = keystore.keys["fingerprint"]
        keystore.loadProblem = KeyPermanentlyInvalidatedException()
        assertEquals(KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED), fingerprint.decryption(nonce))
        fingerprint.encryption().cipher()
        assertNotEquals(old, keystore.keys["fingerprint"])
    }

    @Test
    fun `the app password is encrypted differently each time, without asking the user`() {
        val first = assertNotNull(credentials.encrypt(secret))
        assertNotEquals(first, credentials.encrypt(secret))
        assertEquals(secret, credentials.decrypt(first))
        assertFalse(keystore.parameters.getValue("credentials").isUserAuthenticationRequired)
        credentials.delete()
        assertNull(credentials.decrypt(first))
    }

    @Test
    fun `a damaged app password is not read`() {
        val bytes = assertNotNull(credentials.encrypt(secret)).toByteArray()
        assertNull(credentials.decrypt(Ciphertext(bytes.copyOf(5))))
        assertNull(credentials.decrypt(Ciphertext(bytes.also { it[it.lastIndex] = (it.last() + 1).toByte() })))
    }

    @Test
    fun `a Keystore that fails is reported and does not end the app`() {
        for (problem in problems) {
            keystore.createProblem = problem
            assertNull(pin.createAndSign(content))
            assertNull(credentials.encrypt(secret))
            assertEquals(KeyResult.Failure(KeyFailure.NOT_AVAILABLE), fingerprint.encryption())
        }
    }

    @Test
    fun `a key that cannot be deleted does not end the app`() {
        pin.createAndSign(content)
        keystore.canDelete = false
        pin.delete()
        assertTrue("pin" in keystore.keys)
    }
}
