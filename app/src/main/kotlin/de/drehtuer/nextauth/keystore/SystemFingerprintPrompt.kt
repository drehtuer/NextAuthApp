package de.drehtuer.nextauth.keystore

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricPrompt
import android.hardware.biometrics.BiometricPrompt.AuthenticationCallback
import android.hardware.biometrics.BiometricPrompt.AuthenticationResult
import android.hardware.biometrics.BiometricPrompt.CryptoObject
import android.os.CancellationSignal
import de.drehtuer.nextauth.R
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.KeyFailure
import javax.crypto.Cipher
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Shows the system's prompt with [show] and waits for its answer. */
class SystemFingerprintPrompt(private val show: (CryptoObject, CancellationSignal, AuthenticationCallback) -> Unit) :
    FingerprintPrompt {
    override suspend fun confirm(cipher: Cipher): KeyFailure? = suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        val callback = object : AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: AuthenticationResult?) = answer(null)

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = answer(keyFailure(errorCode))

            // After a finger that was not recognised, the prompt stays open for another try.

            private fun answer(failure: KeyFailure?) {
                if (continuation.isActive) continuation.resume(failure)
            }
        }
        show(CryptoObject(cipher), cancellation, callback)
    }
}

/** What an error of the system's prompt means for unlocking. */
internal fun keyFailure(errorCode: Int): KeyFailure = when (errorCode) {
    BiometricPrompt.BIOMETRIC_ERROR_CANCELED,
    BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
    BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT,
    -> KeyFailure.CANCELLED

    // Too many fingers that were not recognised.
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT,
    -> KeyFailure.REJECTED

    else -> KeyFailure.NOT_AVAILABLE
}

/** Whether this phone has a strong biometric that can be used for quick unlock. */
fun fingerprintSupport(context: Context): FingerprintSupport =
    fingerprintSupport(context.getSystemService(BiometricManager::class.java).canAuthenticate(BIOMETRIC_STRONG))

/** What an answer of the [BiometricManager] means for choosing the fingerprint. */
internal fun fingerprintSupport(answer: Int): FingerprintSupport = when (answer) {
    BiometricManager.BIOMETRIC_SUCCESS -> FingerprintSupport.AVAILABLE
    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> FingerprintSupport.NOT_ENROLLED
    else -> FingerprintSupport.NO_SENSOR
}

/** The prompt of Android with a strong biometric as the only way to answer it. */
fun systemFingerprintPrompt(context: Context) = SystemFingerprintPrompt { crypto, cancellation, callback ->
    val executor = context.mainExecutor
    BiometricPrompt.Builder(context)
        .setTitle(context.getString(R.string.fingerprint_prompt_title))
        .setAllowedAuthenticators(BIOMETRIC_STRONG)
        // The button is a way of cancelling, which the prompt itself does not report.
        .setNegativeButton(context.getString(R.string.fingerprint_prompt_cancel), executor) { _, _ ->
            callback.onAuthenticationError(BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, null)
        }
        .build()
        .authenticate(crypto, cancellation, executor, callback)
}
