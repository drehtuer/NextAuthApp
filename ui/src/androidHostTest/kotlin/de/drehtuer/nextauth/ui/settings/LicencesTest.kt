package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class LicencesTest {
    @Test
    fun `lists the app and all libraries in the order of their names`() {
        val phone = TestPhone(testVault()).unlocked()
        phone.app.open(Screen.Settings)
        phone.app.open(Screen.Licences)
        showApp(phone) {
            onNodeWithText("NextAuth").assertExists()
            for (library in libraries) onNodeWithText(library.name).assertExists()
        }
        assertEquals(libraries.map { it.name }.sortedBy { it.lowercase() }, libraries.map { it.name })
    }

    @Test
    fun `finds the library of a group of modules`() {
        assertEquals("CameraX", libraryOf("androidx.camera.viewfinder")?.name)
        assertEquals("AndroidX, Jetpack Compose", libraryOf("androidx.core")?.name)
        // Only whole parts of the name count.
        assertEquals(null, libraryOf("androidxtra"))
        assertEquals(null, libraryOf("com.example"))
    }
}
