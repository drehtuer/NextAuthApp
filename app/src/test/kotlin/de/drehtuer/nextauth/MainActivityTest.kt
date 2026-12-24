package de.drehtuer.nextauth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.vault.KdbxVaultCodec
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = (compose.activity.application as NextAuthApplication).objects.app
    private val passphrase = "correct horse battery"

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

        compose.onNodeWithText("Open a vault from a file").performClick()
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
        compose.onNodeWithText("Passphrase").performTextInput(passphrase)
        compose.onNodeWithText("Open").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { app.shown.value.screen == Screen.QuickUnlockSetup(isFirst = true) }

        val stored = compose.activity.filesDir.resolve("auth.kdbx").readBytes()
        val opened = assertIs<DecodeResult.Opened>(KdbxVaultCodec().decode(stored, PassphraseHash.of(passphrase)))
        assertEquals(vault.entries.map { it.id }, opened.vault.entries.map { it.id })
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
