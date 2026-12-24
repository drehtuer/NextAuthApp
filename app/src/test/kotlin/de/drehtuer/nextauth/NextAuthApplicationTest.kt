package de.drehtuer.nextauth

import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NextAuthApplicationTest {
    private val application = ApplicationProvider.getApplicationContext<NextAuthApplication>()

    @Test
    fun `starts locked if the phone has a vault`() {
        application.filesDir.resolve("auth.kdbx").writeText("a vault")
        assertEquals(Screen.Unlock(), application.navigator.screen.value)
    }

    @Test
    fun `starts with the first start if it has none`() {
        assertEquals(Screen.FirstStart, application.navigator.screen.value)
    }
}
