package de.drehtuer.nextauth.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The check for all screens finds what it should. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ScreenReaderCheckTest {
    private fun problemOf(content: @Composable () -> Unit): String {
        var message = ""
        runComposeUiTest {
            setContent(content)
            message = assertFailsWith<AssertionError> { assertUsableWithScreenReader() }.message.orEmpty()
        }
        return message
    }

    @Composable
    private fun Title() = Text("Title", Modifier.semantics { heading() })

    @Test
    fun `a named control below a heading is fine`() = runComposeUiTest {
        setContent {
            Title()
            Box(Modifier.size(48.dp).clickable {}.semantics { contentDescription = "Search" })
        }
        assertUsableWithScreenReader()
    }

    @Test
    fun `a control without a name is found`() = assertContains(
        problemOf {
            Title()
            Box(Modifier.size(48.dp).clickable {})
        },
        "without a name",
    )

    @Test
    fun `a screen without a heading is found`() = assertContains(
        problemOf {
            Text("Title")
        },
        "without a heading: [Title]",
    )
}
