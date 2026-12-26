package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.width
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.vault.testContent
import de.drehtuer.nextauth.ui.entries.AddActions
import de.drehtuer.nextauth.ui.entries.AddSheet
import de.drehtuer.nextauth.ui.entries.CurrentCode
import de.drehtuer.nextauth.ui.entries.EntryRow
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What went wrong on the phone at a font size of 200 %. The text needs its real size for this. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(fontScale = 2f, qualifiers = "w411dp-h923dp-420dpi")
class LargeFontTest {
    private fun show(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { NextAuthTheme { content() } }
        test()
    }

    @Test
    fun `the sheet to add an entry opens with all of its ways`() =
        show({ AddSheet(AddActions({}, {}, {}, {}), onClose = {}) }) {
            val end = onNodeWithText("Several entries at once", substring = true, useUnmergedTree = true)
                .getUnclippedBoundsInRoot().bottom
            assertTrue(end < 923.dp, "$end")
        }

    @Test
    fun `buttons of a question that are one below the other end at the same edge`() = show({
        Question("Unlock", "Cancel", {}, confirm = {}, other = {
            PlainButton("Use the long passphrase", Modifier) {}
        }) { Text("Why") }
    }) {
        val other = onNodeWithText("Use the long passphrase").getUnclippedBoundsInRoot()
        val cancel = onNodeWithText("Cancel").getUnclippedBoundsInRoot()
        assertTrue(other.top < cancel.top, "They are beside each other: $other, $cancel")
        assertEquals(other.right, cancel.right)
    }

    @Test
    fun `in a row, the seconds come before the name, and the button to copy is only an icon`() = show({
        val code = CurrentCode("123456", CodeValidity(5.seconds, 30.seconds))
        EntryRow(testContent("GitHub"), code, isCopied = false, {}, {}, {})
    }) {
        onNodeWithText("New code in 5 s, GitHub", useUnmergedTree = true).assertExists()
        onNodeWithText("Copy", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Copy the code").assertExists()
    }

    @Test
    fun `an icon stays beside a text of two lines`() = show({
        Box(Modifier.width(320.dp)) { PlainButton("Open one from Nextcloud", Modifier, Res.drawable.ic_cloud) {} }
    }) {
        val button = onNodeWithText("Open one from Nextcloud").getUnclippedBoundsInRoot()
        assertTrue(button.width < 300.dp, "${button.width}")
    }

    @Test
    fun `the longest title of a screen is not cut off`() = show({ TopBar("Change the passphrase", onBack = {}) }) {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText("Change the passphrase")
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(layout.isLineEllipsized(0))
        assertTrue(layout.layoutInput.style.fontSize >= 16.sp, "${layout.layoutInput.style.fontSize}")
    }

    @Test
    fun `a row keeps its height when its code appears`() {
        val heights = listOf(null, CurrentCode("123456", CodeValidity(30.seconds, 30.seconds))).map { code ->
            var height = 0.dp
            show({ EntryRow(testContent("GitHub"), code, isCopied = false, {}, {}, {}) }) {
                height = onAllNodes(hasClickAction()).onFirst().getUnclippedBoundsInRoot().height
            }
            height
        }
        assertEquals(heights.first(), heights.last())
    }
}
