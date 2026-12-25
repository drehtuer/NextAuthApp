package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.height
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.vault.testContent
import de.drehtuer.nextauth.ui.common.firstLetter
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
        row(code(6)) {
            drawn("GitHub, alice").assertExists()
            drawn("6").assertDoesNotExist()
        }
        row(code(5)) {
            drawn("GitHub, new code in 5 s").assertExists()
            drawn("5").assertExists()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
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
    fun `the circle empties, and the row changes its colour at the end`() = with(LightColors) {
        fun count(seconds: Int, color: Color): Int {
            var count = 0
            row(code(seconds)) {
                val pixels = onAllNodes(hasClickAction()).onFirst().captureToImage().toPixelMap()
                // Only the ring, and not the text beside it.
                val ring = (0..<pixels.height).flatMap { y -> (0..<RING_END).map { x -> pixels[x, y] } }
                count = ring.count { it == color }
            }
            return count
        }
        val full = count(30, onPrimaryContainer)
        val half = count(15, onPrimaryContainer)
        assertTrue(half in full / 3..full * 2 / 3, "$half of $full")
        assertEquals(0, count(30, secondaryContainer))
        assertEquals(0, count(5, primaryContainer))
        assertTrue(count(5, secondaryContainer) > 0)
    }

    @Test
    fun `a long name does not push the seconds out of the row`() = row(code(5)) {
        val layouts = mutableListOf<TextLayoutResult>()
        drawn("GitHub, new code in 5 s")
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        assertEquals(TextOverflow.MiddleEllipsis, layouts.single().layoutInput.overflow)
    }

    @Test
    fun `the circle has the first letter`() {
        assertEquals("G", firstLetter("gitHub"))
        assertEquals("\uD83D\uDD11", firstLetter("\uD83D\uDD11 Key"))
        assertEquals("", firstLetter(""))
    }

    @Test
    fun `the text forms do not contain the code`() {
        assertFalse("123456" in code(6).toString())
    }

    @Test
    fun `an entry is spoken with what it has`() {
        val content = testContent("", account = "alice")
        assertEquals("Show the code of alice", spokenText(content, null))
        val spoken = spokenText(testContent("GitHub").copy(favourite = true), code(1))
        assertEquals("GitHub, alice, favourite, 1 2 3 4 5 6, 1 second left. Hide the code", spoken)
        val withoutCode = testContent("GitHub", "").copy(parameters = null)
        assertEquals("Open the details of GitHub", spokenText(withoutCode, null))
    }

    private companion object {
        const val RING_END = 56
    }
}
