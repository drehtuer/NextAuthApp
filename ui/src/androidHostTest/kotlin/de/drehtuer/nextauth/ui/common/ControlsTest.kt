package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The parts that all screens are made of. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ControlsTest {
    private var clicks = 0

    private fun show(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { content() } }
        test()
    }

    @Test
    fun `the main button can be disabled`() = show({ MainButton("Go", isEnabled = false) { clicks++ } }) {
        onNodeWithText("Go").assertIsNotEnabled().performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun `the main button waits while it is busy`() = show({ MainButton("Go", isBusy = true) { clicks++ } }) {
        onNodeWithText("Go").assertDoesNotExist()
        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `all buttons are high enough to be hit and do what they say`() {
        val buttons = listOf<@Composable () -> Unit>(
            { MainButton("Go") { clicks++ } },
            { TonalButton("Go") { clicks++ } },
            { EdgeButton("Go") { clicks++ } },
            { PlainButton("Go") { clicks++ } },
            { DangerButton("Go") { clicks++ } },
        )
        for (button in buttons) {
            show(button) {
                onNodeWithText("Go").assertIsEnabled().performClick()
                assertTrue(onNodeWithText("Go").getUnclippedBoundsInRoot().run { bottom - top } >= 48.dp)
            }
        }
        assertEquals(buttons.size, clicks)
    }

    @Test
    fun `a checkbox is switched on its whole line`() {
        var isChecked: Boolean? = null
        show({ CheckboxLine("Agree", isChecked = false, "Confirm this") { isChecked = it } }) {
            onNodeWithText("Confirm this").assertIsDisplayed()
            onNodeWithText("Agree").assertIsOff().performClick()
            assertEquals(true, isChecked)
        }
        show({ CheckboxLine("Agree", isChecked = true) {} }) { onNodeWithText("Agree").assertIsOn() }
    }

    @Test
    fun `a field has its hint until there is a problem`() {
        show({ InputField("Key", TextFieldState(), hint = "Spaces are fine") }) {
            onNodeWithText("Spaces are fine", useUnmergedTree = true).assertIsDisplayed()
        }
        show({ InputField("Key", TextFieldState(), problem = "Not valid", hint = "Spaces are fine") }) {
            onNodeWithText("Not valid", useUnmergedTree = true).assertIsDisplayed()
            onNodeWithText("Spaces are fine", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test
    fun `the buttons of a screen are at its lower end, or below a long content`() {
        fun frame(contentHeight: Int, test: ComposeUiTest.() -> Unit) = show({
            Box(Modifier.size(300.dp, 400.dp)) {
                ScreenFrame("Title", bottom = {
                    MainButton("Go") {}
                }) { Text("Text", Modifier.height(contentHeight.dp)) }
            }
        }, test)
        frame(10) { assertTrue(onNodeWithText("Go").getUnclippedBoundsInRoot().bottom.value in 380f..400f) }
        frame(1000) {
            assertTrue(onNodeWithText("Go").getUnclippedBoundsInRoot().bottom > 1000.dp)
            onNodeWithText("Go").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `an input is closed instead of going back`() =
        show({ ScreenFrame("Title", { clicks++ }, isClosed = true) {} }) {
            onNodeWithContentDescription("Back").assertDoesNotExist()
            onNodeWithContentDescription("Close").assertHasClickAction().performClick()
            assertEquals(1, clicks)
        }

    @Test
    fun `waiting says what for`() = show({ Waiting("Opening", "A few seconds") }) {
        onNodeWithText("Opening").assertIsDisplayed()
        onNodeWithText("A few seconds").assertIsDisplayed()
    }
}
