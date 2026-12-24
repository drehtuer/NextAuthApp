package de.drehtuer.nextauth.storage

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.fakes.RoboCursor

@RunWith(RobolectricTestRunner::class)
class PickedFilesTest {
    private val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
    private val uri = Uri.parse("content://files/17")

    private suspend fun pick() = resolver.pickedFile(uri, Dispatchers.Unconfined)

    private fun provide(stream: () -> InputStream) = shadowOf(resolver).registerInputStreamSupplier(uri, stream)

    private fun provideName(vararg rows: Array<Any>) = shadowOf(resolver).setCursor(
        uri,
        RoboCursor().apply {
            setColumnNames(listOf(OpenableColumns.DISPLAY_NAME))
            setResults(rows)
        },
    )

    @Test
    fun `reads name and content`() = runTest {
        provideName(arrayOf("backup.kdbx"))
        provide { "content".byteInputStream() }
        val file = pick()
        assertEquals("backup.kdbx", file.name)
        assertContentEquals("content".encodeToByteArray(), file.read())
        // After a wrong passphrase, the file is read again.
        assertContentEquals("content".encodeToByteArray(), file.read())
    }

    @Test
    fun `without a name, the end of the address is shown`() = runTest {
        assertEquals("17", pick().name)
        provideName()
        assertEquals("17", pick().name)
    }

    @Test
    fun `a file that cannot be read has no content`() = runTest {
        provide { throw SecurityException() }
        assertNull(pick().read())
        provide {
            object : InputStream() {
                override fun read() = throw IOException()
            }
        }
        assertNull(pick().read())
    }

    @Test
    fun `a file that is too large for a vault is not read`() = runTest {
        val limit = 32 * 1024 * 1024
        provide { ByteArrayInputStream(ByteArray(limit)) }
        assertEquals(limit, pick().read()?.size)
        provide { ByteArrayInputStream(ByteArray(limit + 1)) }
        assertNull(pick().read())
    }
}
