package de.drehtuer.nextauth.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ChoicesTest {
    private var selected by mutableStateOf(6)

    private fun choices(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { Choices("Digits", listOf(6, 7, 8), selected, Int::toString) { selected = it } } }
        onNodeWithText("8").performClick()
        onNodeWithText("8").assertIsSelected()
        onNodeWithText("6").assertIsNotSelected()
        assertEquals(8, selected)
        test()
    }

    @Test
    fun `the choices are beside each other`() = choices {
        assertTrue(onNodeWithText("6").getUnclippedBoundsInRoot().run { left < next().left && top == next().top })
    }

    @Test
    @Config(fontScale = 2f)
    fun `with a large font, they are below each other`() = choices {
        assertTrue(onNodeWithText("6").getUnclippedBoundsInRoot().run { left == next().left && top < next().top })
    }

    private fun ComposeUiTest.next() = onNodeWithText("7").getUnclippedBoundsInRoot()
}
