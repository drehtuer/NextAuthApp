package de.drehtuer.nextauth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.qr.qrImage
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.vault.KdbxVaultCodec
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = (compose.activity.application as NextAuthApplication).objects.app
    private val passphrase = "correct horse battery"

    private fun createVault() {
        app.open(Screen.CreateVault)
        compose.onNodeWithText("Passphrase").performTextInput(passphrase)
        compose.onNodeWithText("Repeat the passphrase").performTextInput(passphrase)
        compose.onNodeWithText("I have stored it outside this phone").performScrollTo().performClick()
        compose.onNodeWithText("Create the vault").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.QuickUnlockSetup(isFirst = true) }
    }

    @Test
    fun `stays on the screen when the activity is created again`() {
        app.open(Screen.CreateVault)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Repeat the passphrase").assertIsDisplayed()
    }

    @Test
    fun `going back leads to the previous screen, and from the first one out of the app`() {
        app.open(Screen.CreateVault)
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(Screen.FirstStart, app.shown.value.screen)
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun `opens a KeePass file from the picker and stores its own copy`() {
        val vault = testVault()
        val file = Uri.parse("content://files/backup.kdbx")
        shadowOf(compose.activity.contentResolver).registerInputStreamSupplier(file) {
            KdbxVaultCodec().encode(vault, PassphraseHash.of(passphrase)).inputStream()
        }

        compose.onNodeWithText("Open a KeePass file").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
        compose.runOnUiThread {
            shadowOf(compose.activity).receiveResult(
                request.intent,
                Activity.RESULT_OK,
                Intent().setData(file),
            )
        }
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.OpenVault }
        compose.onNodeWithText("backup.kdbx").assertIsDisplayed()
        compose.onNodeWithText("Passphrase of this file").performTextInput(passphrase)
        compose.onNodeWithText("Open").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.QuickUnlockSetup(isFirst = true) }

        val stored = compose.activity.filesDir.resolve("auth.kdbx").readBytes()
        val opened = assertIs<DecodeResult.Opened>(KdbxVaultCodec().decode(stored, PassphraseHash.of(passphrase)))
        assertEquals(vault.entries.map { it.id }, opened.vault.entries.map { it.id })
    }

    @Test
    fun `is locked in the background after the chosen time, but not when the phone is turned`() {
        createVault()

        val scenario = compose.activityRule.scenario
        scenario.recreate()
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), app.shown.value.screen)

        scenario.moveToState(Lifecycle.State.CREATED)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30))
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), app.shown.value.screen)

        scenario.moveToState(Lifecycle.State.CREATED)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(Screen.Unlock(), app.shown.value.screen)
    }

    @Test
    fun `stays open when a new window takes the place of the old one`() {
        createVault()
        // Android starts the new one before it stops the old one.
        val second = Robolectric.buildActivity(MainActivity::class.java).setup()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), app.shown.value.screen)

        second.pause().stop()
        // Starts the timer.
        shadowOf(Looper.getMainLooper()).idle()
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Screen.Unlock(), app.shown.value.screen)
    }

    @Test
    fun `an image from the picker becomes an entry`() {
        createVault()
        compose.onNodeWithText("Passphrase only").performScrollTo().performClick()
        compose.onNodeWithText("Use only the passphrase").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.EntryList }

        compose.onNodeWithText("Scan a QR code").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Choose an image with a QR code").performScrollTo().performClick()
        val request = shadowOf(compose.activity).run {
            generateSequence { nextStartedActivityForResult }.last { it.intent.action == MediaStore.ACTION_PICK_IMAGES }
        }
        val image = compose.activity.cacheDir.resolve("code.png")
        qrImage("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example", image)
        compose.runOnUiThread {
            shadowOf(compose.activity)
                .receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(image)))
        }
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.EntryList }
        compose.onNodeWithContentDescription("Copy the code").assertIsDisplayed()
    }

    @Test
    fun `screenshots are blocked`() {
        val flags = compose.activity.window.attributes.flags
        assertEquals(WindowManager.LayoutParams.FLAG_SECURE, flags and WindowManager.LayoutParams.FLAG_SECURE)
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
