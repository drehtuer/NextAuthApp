package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.favourites
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Favourites by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class FavouritesTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)

    private fun favourite(provider: String, folder: VaultFolder) =
        testEntry(provider, folder.id).run { copy(content = content.copy(favourite = true)) }

    private val phone = TestPhone(
        Vault(
            listOf(top, work),
            listOf(favourite("Nextcloud", top), favourite("Amazon", work), testEntry("GitHub", top.id)),
        ),
    ).unlocked()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    private fun ComposeUiTest.top(label: String) = onNodeWithContentDescription(label).getUnclippedBoundsInRoot().top

    /** The entry that is at two places, as long as its code is hidden there. */
    private fun ComposeUiTest.nextcloud(index: Int) =
        onAllNodesWithContentDescription("Show the code of Nextcloud, alice, favourite")[index]

    @Test
    fun `favourites are above everything else with their folder, and also at their regular place`() = list {
        val places = listOf(
            onNodeWithText("Favourites").getUnclippedBoundsInRoot().top,
            top("Show the code of Amazon, alice in Work, favourite"),
            nextcloud(0).getUnclippedBoundsInRoot().top,
            onNodeWithText("Entries").getUnclippedBoundsInRoot().top,
            top("Show the code of GitHub, alice"),
            nextcloud(1).getUnclippedBoundsInRoot().top,
        )
        assertEquals(places.sorted(), places)
        onNodeWithText("alice in Work", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `showing the code at one place does not show it at the other`() = list {
        nextcloud(1).performClick()
        val hidden = nextcloud(0).getUnclippedBoundsInRoot().top
        assertTrue(hidden < entryNamed("Hide the code").getUnclippedBoundsInRoot().top)
        nextcloud(0).performClick()
        // Now it is the other way round.
        val shown = entryNamed("Hide the code").getUnclippedBoundsInRoot().top
        assertTrue(shown < nextcloud(0).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `without favourites, there is no area for them`() = showApp(phoneWithEntries()) {
        onNodeWithText("Favourites").assertDoesNotExist()
        // With only one part, it needs no title.
        onNodeWithText("Entries").assertDoesNotExist()
        onNodeWithContentDescription("Show the code of GitHub, alice").assertExists()
    }

    @Test
    fun `the mark is set and removed in the details`() {
        val entry = phone.storedVault().entries.single { it.content.provider == "GitHub" }
        phone.app.open(Screen.EntryDetails(entry.id.toString()))
        list {
            onNodeWithText("Favourite").assertIsOff().performClick()
            waitForIdle()
            onNodeWithText("Favourite").assertIsOn()
            assertTrue(entry.id in phone.storedVault().favourites().map { it.id })
            onNodeWithText("Favourite").performClick()
            waitForIdle()
            onNodeWithText("Favourite").assertIsOff()
        }
    }

    @Test
    fun `a mark that is not saved says so and can be tried again`() {
        val entry = phone.storedVault().entries.single { it.content.provider == "GitHub" }
        phone.app.open(Screen.EntryDetails(entry.id.toString()))
        phone.files.failure = StoreResult.STORAGE_FULL
        list {
            onNodeWithText("Favourite").performClick()
            waitForIdle()
            onNodeWithText("Favourite").assertIsOff()
            onNodeWithText("Not saved. Nothing has changed.").assertExists()
            phone.files.failure = null
            click("Try again")
            waitForIdle()
            onNodeWithText("Favourite").assertIsOn()
        }
    }

    /** Without words for the state, TalkBack is silent when the switch changes after the vault was saved. */
    @Test
    fun `a screen reader says whether an entry is a favourite`() = list {
        onNodeWithContentDescription("Details of GitHub, alice").performClick()
        for (state in listOf("Off", "On", "Off")) {
            onNodeWithText("Favourite").assert(expectValue(SemanticsProperties.StateDescription, state)).performClick()
            waitForIdle()
        }
    }
}
