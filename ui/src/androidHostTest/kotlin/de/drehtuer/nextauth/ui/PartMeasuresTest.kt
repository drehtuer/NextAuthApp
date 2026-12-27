package de.drehtuer.nextauth.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.Choices
import de.drehtuer.nextauth.ui.common.DangerButton
import de.drehtuer.nextauth.ui.common.DetailRow
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_key
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sizes, gaps and colours in the design handoff of the parts that all screens are made of. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h924dp-mdpi")
class PartMeasuresTest {
    private fun show(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { content() } }
        test()
    }

    @Test
    fun `rows with two lines are 64 dp high`() = show({
        RowGroup {
            InfoRow(Res.drawable.ic_key, "One")
            InfoRow(Res.drawable.ic_key, "Two", "lines")
            DetailRow("Label", "Text")
        }
    }) {
        val one = onNodeWithText("One").box
        val two = onNodeWithText("Two").box
        // 16 dp are above the only line of a row with 56 dp, and 10 dp above the first of two lines in 64 dp.
        assertGap(16.dp + 24.dp + 10.dp, two.top - one.top)
        assertGap(10.dp + 12.dp, onNodeWithText("Label", substring = true).box.top - onNodeWithText("lines").box.bottom)
    }

    @Test
    fun `the button of a banner keeps its distance from the text`() =
        show({ ProblemBanner(Notice("Title", "Text"), "Try again") }) {
            val gap = onNodeWithText("Try again").box.top - onNodeWithText("Text").box.bottom
            assertTrue(gap >= 8.dp, "$gap")
        }

    @Test
    fun `a disabled button that deletes looks like any other disabled button`() {
        var expected = Color.Unspecified
        show({
            expected = MaterialTheme.colorScheme.surfaceContainerHigh
            DangerButton("Remove", isEnabled = false) {}
        }) { assertEquals(expected, onNodeWithText("Remove").colorAt(24, 6)) }
    }

    @Test
    fun `what is not chosen has the colour of what is below it`() = show({
        Surface(color = Color.Red) { Column { Choices("Order", listOf("A", "B"), "A", { it }) {} } }
    }) { assertEquals(Color.Red, onNodeWithText("B").colorAt(12, 24)) }
}
