package de.drehtuer.nextauth

import android.app.Application
import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClipboardTest {
    @Test
    fun `a copied code is marked as sensitive`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        copySensitive(context, "123456")
        val clip = checkNotNull(context.getSystemService(ClipboardManager::class.java).primaryClip)
        assertEquals("123456", clip.getItemAt(0).text)
        assertTrue(clip.description.extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
    }
}
