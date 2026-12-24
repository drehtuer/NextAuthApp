package de.drehtuer.nextauth

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppObjectsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `starts locked if the phone has a vault`() {
        context.filesDir.resolve("auth.kdbx").writeText("a vault")
        assertEquals(Screen.Unlock(), AppObjects(context).app.shown.value.screen)
    }

    @Test
    fun `starts with the first start if it has none`() {
        assertEquals(Screen.FirstStart, AppObjects(context).app.shown.value.screen)
    }
}
