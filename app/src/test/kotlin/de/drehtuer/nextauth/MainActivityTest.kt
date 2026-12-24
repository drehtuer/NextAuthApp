package de.drehtuer.nextauth

import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val application get() = compose.activity.application as NextAuthApplication
    private val navigator get() = application.navigator

    @Test
    fun `starts without a vault, and stays on the screen when the activity is created again`() {
        compose.onNodeWithText("NextAuth: FirstStart").assertIsDisplayed()
        navigator.dispatch(NavigationEvent.Open(Screen.CreateVault))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("NextAuth: CreateVault").assertIsDisplayed()
    }

    @Test
    fun `going back leads to the previous screen, and from the first one out of the app`() {
        navigator.dispatch(NavigationEvent.Open(Screen.CreateVault))
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(Screen.FirstStart, navigator.screen.value)
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun `screenshots are blocked`() {
        val flags = compose.activity.window.attributes.flags
        assertEquals(WindowManager.LayoutParams.FLAG_SECURE, flags and WindowManager.LayoutParams.FLAG_SECURE)
    }
}
