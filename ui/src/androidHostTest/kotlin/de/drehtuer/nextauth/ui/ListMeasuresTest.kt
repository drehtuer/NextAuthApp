package de.drehtuer.nextauth.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sizes, gaps and colours of the list and its sheets in the design handoff. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h924dp-mdpi")
class ListMeasuresTest {
    private val top = testFolder("NextAuth", parent = null)

    @Test
    fun `the parts of the list are 16 dp apart, with their titles 8 dp above them`() =
        showApp(TestPhone(testVault()).unlocked()) {
            val favourite = labelled("Show the code of Bücher")
            assertGap(8.dp, favourite.top - title("Favourites").bottom)
            assertGap(16.dp, title("Folders").top - favourite.bottom)
            val folder = labelled("Work, ")
            assertGap(8.dp, folder.top - title("Folders").bottom)
            assertGap(16.dp, title("Entries").top - folder.bottom)
        }

    @Test
    fun `whatever is first in the list is 8 dp below the bar`() {
        val work = testFolder("Work", top.id)
        fun firstTop(vault: Vault, find: ComposeUiTest.() -> Dp) {
            var place = 0.dp
            showApp(TestPhone(vault).unlocked()) { place = find() - onNodeWithContentDescription("More").box.bottom }
            // The bar ends 12 dp below its icons.
            assertGap(12.dp + 8.dp, place)
        }
        firstTop(testVault()) { title("Favourites").top }
        firstTop(Vault(listOf(top, work), listOf(testEntry("A", work.id)))) { title("Folders").top }
        firstTop(Vault(listOf(top), listOf(testEntry("A", top.id)))) { labelled("Show the code of A").top }
    }

    @Test
    fun `the titles in the sheet for sorting are 8 dp above the choice`() = showApp(TestPhone(testVault()).unlocked()) {
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Sort").performClick()
        waitForIdle()
        for (title in listOf("Entries by", "Folders by")) {
            assertGap(8.dp, onNodeWithContentDescription(title).box.top - title(title).bottom)
        }
    }

    @Test
    fun `the sheet for adding is 16 dp from the edges, and its content a little more`() =
        showApp(TestPhone(testVault()).unlocked()) {
            onNodeWithText("Add").performClick()
            waitForIdle()
            assertGap(24.dp, title("Add an entry").left)
            assertGap(16.dp, onNode(hasText("Scan a QR code") and hasClickAction()).box.left)
        }

    @Test
    fun `the folders to move to are a group like any other`() {
        var expected = Color.Unspecified
        runComposeUiTest {
            val phone = TestPhone(testVault()).unlocked()
            setContent {
                NextAuthTheme { expected = MaterialTheme.colorScheme.surfaceContainer }
                App(phone.app, phone)
            }
            onNodeWithContentDescription("More").performClick()
            onNodeWithText("Select entries").performClick()
            onNodeWithContentDescription("Select all").performClick()
            onNodeWithContentDescription("Move to a folder").performClick()
            waitForIdle()
            assertEquals(expected, onNode(hasText("Top level") and hasClickAction()).colorAt(200, 4))
        }
    }

    @Test
    fun `an empty folder has a button as wide as its text`() {
        val family = testFolder("Family", top.id)
        showApp(TestPhone(Vault(listOf(top, family), listOf(testEntry("A", top.id)))).unlocked()) {
            onNodeWithContentDescription("Family, ", substring = true).performClick()
            waitForIdle()
            val button = onNodeWithText("Move entries here").box
            assertTrue(button.right - button.left < 250.dp, "$button")
        }
    }
}
