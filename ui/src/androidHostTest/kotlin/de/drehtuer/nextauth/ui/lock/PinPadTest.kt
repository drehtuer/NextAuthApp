package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class PinPadTest {
    private val input = PinInput()
    private val confirmed = mutableListOf<String>()

    private fun pad(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { PinPad(input, problem = null) { confirmed += input.take() } } }
        test()
    }

    @Test
    fun `the keys enter and delete digits, and only a whole PIN can be confirmed`() = pad {
        for (digit in "10203") onNodeWithText("$digit").performClick()
        onNodeWithContentDescription("5 digits entered").assertIsDisplayed()
        onNodeWithContentDescription("Unlock").assertIsNotEnabled()
        onNodeWithContentDescription("Delete the last digit").performClick()
        for (digit in "456") onNodeWithText("$digit").performClick()
        onNodeWithContentDescription("7 digits entered").assertIsDisplayed()
        onNodeWithContentDescription("Unlock").performClick()
        assertEquals(listOf("1020456"), confirmed)
        onNodeWithContentDescription("0 digits entered").assertIsDisplayed()
    }

    @Test
    fun `a connected keyboard works as well`() = pad {
        val pad = onNode(isFocused())
        pad.performKeyInput { pressKey(Key.One) }
        onNodeWithContentDescription("1 digit entered").assertIsDisplayed()
        pad.performKeyInput {
            pressKey(Key.A)
            pressKey(Key.Enter)
            pressKey(Key.Backspace)
            for (key in listOf(Key.Six, Key.Five, Key.Four, Key.Three, Key.Two, Key.One)) pressKey(key)
        }
        assertEquals(emptyList(), confirmed)
        pad.performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf("654321"), confirmed)
    }

    @Test
    fun `its text form does not contain the PIN`() {
        for (digit in "123456") input.add(digit)
        assertFalse("123456" in input.toString())
    }
}
