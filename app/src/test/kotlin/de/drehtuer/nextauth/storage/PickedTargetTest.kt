package de.drehtuer.nextauth.storage

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PickedTargetTest {
    private val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
    private val uri = Uri.parse("content://files/document/17")

    private suspend fun write() =
        resolver.pickedTarget(uri, Dispatchers.Unconfined).write("content".encodeToByteArray())

    private fun provide(stream: OutputStream) = shadowOf(resolver).registerOutputStream(uri, stream)

    @Test
    fun `writes the content and closes the file`() = runTest {
        var isClosed = false
        val stream = object : ByteArrayOutputStream() {
            override fun close() {
                isClosed = true
            }
        }
        provide(stream)
        assertTrue(write())
        assertEquals("content", stream.toString())
        assertTrue(isClosed)
        assertEquals("17", resolver.pickedTarget(uri, Dispatchers.Unconfined).name)
    }

    @Test
    fun `a server may refuse the file only when it is closed`() = runTest {
        provide(
            object : ByteArrayOutputStream() {
                override fun close() = throw IOException()
            },
        )
        assertFalse(write())
    }

    @Test
    fun `a place that refuses the app is reported`() = runTest {
        provide(
            object : OutputStream() {
                override fun write(byte: Int) = throw SecurityException()
            },
        )
        assertFalse(write())
    }
}
