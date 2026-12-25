package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Other apps can read the semantics through the accessibility interface of Android. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class SecretFieldTest {
    private val state = TextFieldState()

    @Test
    fun `a PIN stays hidden`() = runComposeUiTest {
        setContent { SecretField("PIN", state, isPassphrase = false) }
        onNodeWithContentDescription("Show the passphrase").assertDoesNotExist()
    }

    private fun ComposeUiTest.node() = onNode(hasSetTextAction())

    private fun ComposeUiTest.spoken() = node().fetchSemanticsNode().config.run {
        listOf(SemanticsProperties.EditableText, SemanticsProperties.InputText).map { this[it].text }
    }

    @Test
    fun `the accessibility interface gets no secret, but its length`() = runComposeUiTest {
        setContent { SecretField("Passphrase", state) }
        assertEquals(listOf("", ""), spoken())
        node().performTextInput("s3cret")
        assertEquals(listOf("••••••", "••••••"), spoken())
        assertFalse("s3cret" in node().fetchSemanticsNode().config.toString())
        assertEquals("s3cret", state.text.toString())
    }

    @Test
    fun `a secret that the user makes visible can be read`() = runComposeUiTest {
        setContent { SecretField("Passphrase", state) }
        node().performTextInput("s3cret")
        onNodeWithContentDescription("Show the passphrase").performClick()
        waitForIdle()
        assertEquals(listOf("s3cret", "s3cret"), spoken())
    }

    @Test
    fun `a visible secret is hidden again when the app is no longer in front`() = runComposeUiTest {
        var isInFront by mutableStateOf(true)
        setContent {
            val window = object : WindowInfo {
                override val isWindowFocused get() = isInFront
            }
            CompositionLocalProvider(LocalWindowInfo provides window) { SecretField("Passphrase", state) }
        }
        node().performTextInput("s3cret")
        onNodeWithContentDescription("Show the passphrase").performClick()
        isInFront = false
        waitForIdle()
        isInFront = true
        waitForIdle()
        assertEquals(listOf("••••••", "••••••"), spoken())
    }
}
