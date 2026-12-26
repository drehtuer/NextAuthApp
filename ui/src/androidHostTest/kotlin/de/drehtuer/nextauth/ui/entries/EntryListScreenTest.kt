package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Showing codes by the scenarios of the `otp-codes` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryListScreenTest {
    private val phone = phoneWithEntries()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `after unlocking, no code is visible`() = list {
        assertEquals("Show the code of GitHub, alice", spoken("GitHub"))
        onNodeWithContentDescription("Copy the code").assertDoesNotExist()
        entryNamed("GitHub").assertIsDisplayed()
    }

    @Test
    fun `tapping an entry shows its code, and tapping it again hides it`() = list {
        entryNamed("GitHub").performClick()
        assertEquals("GitHub, alice, 2 8 7 0 8 2, 30 seconds left. Hide the code", spoken("GitHub"))
        entryNamed("GitHub").performClick()
        assertEquals("Show the code of GitHub, alice", spoken("GitHub"))
    }

    @Test
    fun `there is only one code, with the period of its own entry`() = list {
        entryNamed("GitHub").performClick()
        entryNamed("Slow").performClick()
        assertEquals("Show the code of GitHub, alice", spoken("GitHub"))
        assertEquals("30 seconds left. Hide the code", spoken("Slow").substringAfterLast(", "))
        pass(phone, 29)
        assertEquals("1 second left. Hide the code", spoken("Slow").substringAfterLast(", "))
        pass(phone, 1)
        assertEquals("60 seconds left. Hide the code", spoken("Slow").substringAfterLast(", "))
    }

    @Test
    fun `the next code appears by itself`() = list {
        phone.time = Instant.fromEpochSeconds(1_111_111_108)
        entryNamed("Long").performClick()
        assertEquals("Long, alice, 0 7 0 8 1 8 0 4, 2 seconds left. Hide the code", spoken("Long"))
        pass(phone, 3)
        assertEquals("Long, alice, 1 4 0 5 0 4 7 1, 29 seconds left. Hide the code", spoken("Long"))
    }

    /**
     * TalkBack repeats an item with the focus when its description or state changes, but not when its text does. In a
     * live region, it reads every change.
     */
    @Test
    fun `a code is announced once when it appears, and the countdown never`() = list {
        fun announced() = entryNamed("GitHub").fetchSemanticsNode().config.run {
            listOf(
                SemanticsProperties.ContentDescription,
                SemanticsProperties.StateDescription,
                SemanticsProperties.ProgressBarRangeInfo,
            ).forEach { assertNull(getOrNull(it)) }
            getOrNull(SemanticsProperties.LiveRegion) != null
        }
        entryNamed("GitHub").performClick()
        assertTrue(announced())
        // Until after the next code appears.
        repeat(31) {
            pass(phone, 1)
            assertFalse(announced(), "after ${it + 1} s")
        }
        entryNamed("GitHub").performClick()
        entryNamed("GitHub").performClick()
        assertTrue(announced())
    }
}
