package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.height
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.vault.testContent
import de.drehtuer.nextauth.ui.theme.LightColors
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryRowTest {
    private fun code(seconds: Int) = CurrentCode("123456", CodeValidity(seconds.seconds, 30.seconds))

    private fun row(code: CurrentCode?, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { EntryRow(testContent("GitHub"), code, isCopied = false, {}, {}, {}) } }
        test()
    }

    /** What is drawn, which is more than what a screen reader gets. */
    private fun ComposeUiTest.drawn(text: String) = onNodeWithText(text, useUnmergedTree = true)

    @Test
    fun `the seconds appear when the code is about to change`() {
        row(code(6)) { drawn("6 s left").assertDoesNotExist() }
        row(code(5)) { drawn("5 s left").assertExists() }
    }

    @Test
    fun `the row keeps its height when a code appears`() {
        val heights = listOf(null, code(30), code(5)).map { code ->
            var height = 0f
            row(code) { height = onAllNodes(hasClickAction()).onFirst().getUnclippedBoundsInRoot().height.value }
            height
        }
        assertEquals(1, heights.distinct().size, "$heights")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the circle empties, and changes its colour at the end`() {
        fun filled(seconds: Int, color: Color): Int {
            var count = 0
            row(code(seconds)) {
                val pixels = onAllNodes(hasClickAction()).onFirst().captureToImage().toPixelMap()
                // The code itself has the colour of normal text.
                count = pixels.buffer.count { Color(it) == color }
            }
            return count
        }
        val full = filled(30, LightColors.primary)
        val half = filled(15, LightColors.primary)
        assertTrue(half in full / 3..full * 2 / 3, "$half of $full")
        assertEquals(0, filled(5, LightColors.primary))
        assertTrue(filled(5, LightColors.error) > 0)
    }

    @Test
    fun `the text forms do not contain the code`() {
        assertFalse("123456" in code(6).toString())
    }

    @Test
    fun `an entry is spoken with what it has`() {
        val content = testContent("", account = "alice")
        assertEquals("alice", spokenText(content, null))
        assertEquals("GitHub, alice, 1 2 3 4 5 6, 1 second left", spokenText(testContent("GitHub"), code(1)))
        assertEquals("GitHub, no code", spokenText(testContent("GitHub", "").copy(parameters = null), null))
    }
}
