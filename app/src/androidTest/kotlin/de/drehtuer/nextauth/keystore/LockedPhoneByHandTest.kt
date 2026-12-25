package de.drehtuer.nextauth.keystore

import android.app.KeyguardManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Needs somebody who locks the phone after the test has started, so it runs only with `-e byHand true`. */
@RunWith(AndroidJUnit4::class)
class LockedPhoneByHandTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private val pinKey = KeystorePinKey("test-locked")
    private val content = byteArrayOf(1, 2, 3)

    @After
    fun deleteKey() = pinKey.delete()

    @Test
    fun thePinKeyWorksOnlyWhileThePhoneIsUnlocked() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("byHand") == "true")
        assertTrue(keyguard.isDeviceSecure, "The phone needs a screen lock")
        assertFalse(keyguard.isDeviceLocked, "The phone has to be unlocked first")
        assertNotNull(pinKey.createAndSign(content))
        Log.i("ByHand", "Waiting for the phone to be locked")
        val end = SystemClock.elapsedRealtime() + TIMEOUT
        while (!keyguard.isDeviceLocked && SystemClock.elapsedRealtime() < end) SystemClock.sleep(200)
        assertTrue(keyguard.isDeviceLocked, "Nobody has locked the phone")
        assertNull(pinKey.sign(content))
    }

    private companion object {
        const val TIMEOUT = 120_000L
    }
}
