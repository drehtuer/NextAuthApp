package de.drehtuer.nextauth.keystore

import android.app.KeyguardManager
import android.os.SystemClock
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

/** Locks the phone, so it runs only with `-e byHand true`. Somebody has to unlock the phone before and afterwards. */
@RunWith(AndroidJUnit4::class)
class LockedPhoneByHandTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val keyguard = instrumentation.targetContext.getSystemService(KeyguardManager::class.java)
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
        instrumentation.uiAutomation.executeShellCommand("input keyevent SLEEP").close()
        val end = SystemClock.elapsedRealtime() + TIMEOUT
        while (!keyguard.isDeviceLocked && SystemClock.elapsedRealtime() < end) SystemClock.sleep(200)
        assertTrue(keyguard.isDeviceLocked, "The phone did not lock itself")
        assertNull(pinKey.sign(content))
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
