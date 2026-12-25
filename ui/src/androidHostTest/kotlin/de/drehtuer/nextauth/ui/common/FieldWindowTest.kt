package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.App
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.entries.EntryListModel
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Without this, a new kind of text field could take part in autofill. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class FieldWindowTest {
    private var calls = 0

    private fun show(content: @Composable () -> Unit) = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalFieldWindow provides { SideEffect { calls++ } }, content) }
        waitForIdle()
    }

    @Test
    fun `a field for text prepares its window`() {
        show { InputField("Name", TextFieldState()) }
        assertEquals(1, calls)
    }

    @Test
    fun `a field for a secret prepares its window`() {
        show { SecretField("Passphrase", TextFieldState()) }
        assertEquals(1, calls)
    }

    @Test
    fun `the search prepares its window`() {
        val phone = TestPhone(testVault()).unlocked()
        phone.model<EntryListModel>().startSearch()
        show { App(phone.app, phone) }
        assertEquals(1, calls)
    }
}
