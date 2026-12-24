package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import de.drehtuer.nextauth.ui.theme.LightColors
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Highlighting the QR codes that the camera sees. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class CodeHighlightsTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val code = "otpauth://totp/GitHub:bob?secret=JBSWY3DPEHPK3PXP&issuer=GitHub"

    private fun onScreen(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.Scan)
        showApp(phone, test)
    }

    /** Shows QR codes to the camera, with their left upper corners at these places. */
    private fun ComposeUiTest.show(vararg codes: Pair<String, Float>) {
        val found = codes.map { (text, place) ->
            val end = place + CODE_SIZE
            val corners = listOf(place to place, end to place, end to end, place to end)
            FoundCode(text, corners.map { (x, y) -> PicturePoint(x, y) })
        }
        runOnIdle { phone.showToCamera(found) }
        waitForIdle()
    }

    @Test
    fun `highlights the codes and uses the one that the user taps`() = onScreen {
        onNodeWithText("Point the camera at the QR code", substring = true).assertIsDisplayed()
        // The last one is outside of what the screen shows.
        show("https://example.org" to 10f, code to 150f, "outside" to 5000f)
        onNodeWithText("Tap the highlighted QR code to add it.").assertIsDisplayed()
        onAllNodesWithContentDescription("Use this QR code").assertCountEquals(2)
        assertEquals(Screen.Scan, phone.screen)
        onNodeWithText("Camera picture").performTouchInput { click(Offset(150f + CODE_SIZE / 2, 150f + CODE_SIZE / 2)) }
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals("GitHub", phone.storedVault().entries.last().content.provider)
    }

    @Test
    fun `a tap next to the codes does nothing, and one without a place is not highlighted`() = onScreen {
        runOnIdle { phone.showToCamera(listOf(FoundCode(code, emptyList()))) }
        waitForIdle()
        onNodeWithContentDescription("Use this QR code").assertDoesNotExist()
        onNodeWithText("Tap the highlighted QR code", substring = true).assertDoesNotExist()
        show("outside" to 5000f)
        onNodeWithText("Tap the highlighted QR code", substring = true).assertDoesNotExist()
        show(code to 10f)
        onNodeWithText("Camera picture").performTouchInput { click(bottomRight - Offset(5f, 5f)) }
        waitForIdle()
        assertEquals(Screen.Scan, phone.screen)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `draws a filled shape with a border along the corners of a turned code`() = runComposeUiTest {
        val corners = listOf(100f to 20f, 180f to 100f, 100f to 180f, 20f to 100f).map { (x, y) -> PicturePoint(x, y) }
        setContent {
            NextAuthTheme {
                val size = with(LocalDensity.current) { 200.toDp() }
                CodeHighlights(
                    listOf(FoundCode(code, corners)),
                    onChoose = {},
                    Modifier.size(size).background(Color.White).testTag("view"),
                )
            }
        }
        val pixels = onNodeWithTag("view").captureToImage().toPixelMap()
        assertEquals(LightColors.primary, pixels[60, 140])
        assertEquals(Color.White, pixels[35, 165])
        val inside = pixels[100, 100]
        assertTrue(inside != Color.White && inside != LightColors.primary, "$inside")
    }

    private companion object {
        const val CODE_SIZE = 100f
    }
}
