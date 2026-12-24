package de.drehtuer.nextauth.keystore

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricPrompt
import android.hardware.biometrics.BiometricPrompt.AuthenticationCallback
import android.hardware.biometrics.BiometricPrompt.CryptoObject
import android.os.CancellationSignal
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.KeyFailure
import javax.crypto.Cipher
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBiometricManager
import org.robolectric.shadows.ShadowBiometricPrompt

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SystemFingerprintPromptTest {
    private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    private lateinit var crypto: CryptoObject
    private lateinit var cancellation: CancellationSignal
    private lateinit var callback: AuthenticationCallback
    private val prompt = SystemFingerprintPrompt { crypto, cancellation, callback ->
        this.crypto = crypto
        this.cancellation = cancellation
        this.callback = callback
    }

    private fun TestScope.confirm() = async { prompt.confirm(cipher) }.also { runCurrent() }

    @Test
    fun `a recognised fingerprint confirms the cipher`() = runTest {
        val answer = confirm()
        assertSame(cipher, crypto.cipher)
        callback.onAuthenticationSucceeded(null)
        assertNull(answer.await())
    }

    @Test
    fun `a finger that is not recognised can be tried again`() = runTest {
        val answer = confirm()
        callback.onAuthenticationFailed()
        runCurrent()
        assertFalse(answer.isCompleted)
        callback.onAuthenticationSucceeded(null)
        assertNull(answer.await())
    }

    @Test
    fun `only the first answer counts`() = runTest {
        val answer = confirm()
        callback.onAuthenticationError(BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, null)
        callback.onAuthenticationSucceeded(null)
        assertEquals(KeyFailure.CANCELLED, answer.await())
    }

    @Test
    fun `leaving the screen closes the prompt`() = runTest {
        val answer = confirm()
        assertFalse(cancellation.isCanceled)
        answer.cancel()
        assertTrue(cancellation.isCanceled)
        callback.onAuthenticationSucceeded(null)
    }

    @Test
    fun `the prompt of the system gives its answer`() = runTest {
        val prompt = systemFingerprintPrompt(ApplicationProvider.getApplicationContext())
        val confirmed = async { prompt.confirm(cipher) }.also { runCurrent() }
        ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(confirmed.await())

        val cancelled = async { prompt.confirm(cipher) }.also { runCurrent() }
        ShadowBiometricPrompt.authenticateCurrentSessionWithError(BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, "")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeyFailure.CANCELLED, cancelled.await())
    }

    @Test
    fun `each error has a meaning`() {
        val meanings = mapOf(
            BiometricPrompt.BIOMETRIC_ERROR_CANCELED to KeyFailure.CANCELLED,
            BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED to KeyFailure.CANCELLED,
            BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT to KeyFailure.CANCELLED,
            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT to KeyFailure.REJECTED,
            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT to KeyFailure.REJECTED,
            BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS to KeyFailure.NOT_AVAILABLE,
            BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE to KeyFailure.NOT_AVAILABLE,
        )
        for ((error, meaning) in meanings) assertEquals(meaning, keyFailure(error), "error $error")
    }

    @Test
    fun `the reason why the fingerprint cannot be chosen is known`() {
        val answers = mapOf(
            BiometricManager.BIOMETRIC_SUCCESS to FingerprintSupport.AVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED to FingerprintSupport.NOT_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE to FingerprintSupport.NO_SENSOR,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE to FingerprintSupport.NO_SENSOR,
        )
        for ((answer, support) in answers) assertEquals(support, fingerprintSupport(answer), "answer $answer")
    }

    @Test
    fun `the phone is asked for a strong biometric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = Shadow.extract<ShadowBiometricManager>(context.getSystemService(BiometricManager::class.java))
        manager.setAuthenticatorType(BIOMETRIC_WEAK)
        manager.setCanAuthenticate(true)
        assertNotEquals(FingerprintSupport.AVAILABLE, fingerprintSupport(context))
        manager.setAuthenticatorType(BIOMETRIC_STRONG)
        manager.setCanAuthenticate(true)
        assertEquals(FingerprintSupport.AVAILABLE, fingerprintSupport(context))
    }
}
