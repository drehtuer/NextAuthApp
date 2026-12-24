package de.drehtuer.nextauth.keystore

import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.drehtuer.nextauth.MainActivity
import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.KeyResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput.Fingerprint
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks that need a finger on the sensor. They run only with `-e byHand true`, one at a time. README.adoc, "Keystore
 * tests", says what to do in each.
 */
@RunWith(AndroidJUnit4::class)
class FingerprintByHandTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val keys =
        PhoneQuickUnlockKeys(KeystorePinKey(ALIAS), KeystoreFingerprintKey(ALIAS), systemFingerprintPrompt(context))
    private val accessKey = randomSecret()

    @Before
    fun onlyByHand() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("byHand") == "true")
    }

    @Test
    fun recognised() = inApp {
        val wrapped = assertIs<KeyResult.Success<Ciphertext>>(keys.wrap(accessKey, Fingerprint)).value
        assertEquals(KeyResult.Success(accessKey), keys.unwrap(wrapped, Fingerprint))
    }

    @Test
    fun cancelled() = inApp {
        assertEquals(KeyResult.Failure(KeyFailure.CANCELLED), keys.wrap(accessKey, Fingerprint))
    }

    /** Creates a key, for [afterANewFingerprint]. */
    @Test
    fun beforeANewFingerprint() = inApp {
        assertIs<KeyResult.Success<Ciphertext>>(keys.wrap(accessKey, Fingerprint))
    }

    @Test
    fun afterANewFingerprint() = inApp {
        val anyData = Ciphertext(ByteArray(60))
        assertEquals(KeyResult.Failure(KeyFailure.BIOMETRIC_CHANGED), keys.unwrap(anyData, Fingerprint))
        // Setting it up again makes a new key.
        assertIs<KeyResult.Success<Ciphertext>>(keys.wrap(accessKey, Fingerprint))
    }

    /** The system shows its prompt only for an app on the screen. */
    private fun inApp(check: suspend () -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use {
            Log.i("ByHand", "Waiting for the finger")
            runBlocking { check() }
        }
    }

    private companion object {
        const val ALIAS = "test-by-hand"
    }
}
