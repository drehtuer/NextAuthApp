package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.common.PickedTarget
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Exporting by the scenario of the `vault` spec. The copy is the stored file, so it opens like this one. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ExportCopyTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val zone = TimeZone.getDefault()
    private var copy: ByteArray? = null

    private fun target(isWritable: Boolean = true) = PickedTarget("my copy.kdbx") {
        if (isWritable) copy = it
        isWritable
    }

    private fun settings(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.Settings)
        showApp(phone, test)
    }

    @AfterTest
    fun resetZone() = TimeZone.setDefault(zone)

    @Test
    fun `asks for the place with the day in the name`() {
        // In Berlin, the next day has already begun.
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        phone.time = Instant.parse("2026-12-24T23:30:00Z")
        settings {
            click("Export a copy")
            assertEquals(listOf("copy auth-2026-12-25.kdbx"), phone.requests)
        }
    }

    @Test
    fun `saves the encrypted vault as it is`() = settings {
        phone.app.copyTargetChosen(target())
        waitForIdle()
        assertContentEquals(phone.files.vault, copy)
        onNodeWithText("A copy was saved").assertExists()
        onNodeWithText("my copy.kdbx opens with the passphrase you use now.").assertExists()
        // The next attempt has its own outcome.
        click("Export a copy")
        waitForIdle()
        onNodeWithText("A copy was saved").assertDoesNotExist()
    }

    @Test
    fun `says if the copy was not saved`() = settings {
        phone.app.copyTargetChosen(target(isWritable = false))
        waitForIdle()
        onNodeWithText("The copy was not saved").assertExists()
        onNodeWithText("Choose another place.").assertExists()
    }

    @Test
    fun `without a readable vault, nothing is written`() = settings {
        phone.files.vault = null
        phone.app.copyTargetChosen(target())
        waitForIdle()
        assertNull(copy)
        onNodeWithText("The copy was not saved").assertExists()
    }

    @Test
    fun `if the app was locked meanwhile, the copy is saved, and the outcome appears after unlocking`() = settings {
        phone.app.lock()
        phone.app.copyTargetChosen(target())
        assertContentEquals(phone.files.vault, copy)
        assertEquals(Screen.Unlock(), phone.screen)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
        onNodeWithText("A copy was saved").assertExists()
        // It is told only once.
        phone.app.back()
        phone.app.open(Screen.Settings)
        waitForIdle()
        onNodeWithText("A copy was saved").assertDoesNotExist()
    }
}
