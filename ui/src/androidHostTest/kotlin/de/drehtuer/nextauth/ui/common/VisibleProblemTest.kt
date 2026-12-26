package de.drehtuer.nextauth.ui.common

import android.graphics.Insets
import android.view.ViewGroup
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import kotlin.test.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With a keyboard on a phone in landscape, there is only room for the field. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h360dp-land-mdpi")
class VisibleProblemTest {
    private var problem by mutableStateOf<String?>(null)

    private fun field(test: AndroidComposeUiTest<ComponentActivity>.() -> Unit) =
        runAndroidComposeUiTest(ComponentActivity::class.java) {
            runOnUiThread { checkNotNull(activity).window.setDecorFitsSystemWindows(false) }
            setContent {
                NextAuthTheme {
                    Column(Modifier.imePadding().height(360.dp).verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.height(100.dp))
                        SecretField("Passphrase", TextFieldState(), problem = problem)
                        Spacer(Modifier.height(400.dp))
                    }
                }
            }
            test()
        }

    /** Android tells the size of the keyboard to the content of the window. */
    private fun AndroidComposeUiTest<ComponentActivity>.showKeyboard(height: Int) {
        runOnUiThread {
            val content = checkNotNull(activity).findViewById<ViewGroup>(android.R.id.content)
            val insets = WindowInsets.Builder()
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, height))
                .setVisible(WindowInsets.Type.ime(), true)
                .build()
            content.getChildAt(0).dispatchApplyWindowInsets(insets)
        }
        waitForIdle()
    }

    private fun AndroidComposeUiTest<ComponentActivity>.focus() = onNode(hasSetTextAction()).requestFocus()

    @Test
    fun `a problem that appears is not behind the keyboard`() = field {
        focus()
        showKeyboard(KEYBOARD)
        problem = WRONG
        onNodeWithText(WRONG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a problem stays visible when the keyboard opens`() {
        problem = WRONG
        field {
            focus()
            showKeyboard(KEYBOARD)
            onNodeWithText(WRONG, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test
    fun `the problem of a field without the focus does not move the screen`() = field {
        showKeyboard(KEYBOARD)
        problem = WRONG
        onNodeWithText(WRONG, useUnmergedTree = true).assertIsNotDisplayed()
    }

    private companion object {
        const val WRONG = "Wrong passphrase"

        /** Leaves room for the field, but not for what is below it. */
        const val KEYBOARD = 195
    }
}
