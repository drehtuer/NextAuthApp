package de.drehtuer.nextauth.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Size
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.nio.ByteBuffer
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureFilesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val codes = ZxingQrCodes()

    @Test
    fun `reads the QR code of a screenshot`() = runTest {
        val file = File(context.cacheDir, "picture.png")
        qrImage(URI, file)
        val picture = assertNotNull(context.contentResolver.greyPicture(Uri.fromFile(file)))
        assertEquals(listOf(URI), codes.read(picture).map { it.text })
    }

    @Test
    fun `a camera picture has its own distance between the rows`() {
        val picture = greyPicture(ByteBuffer.wrap(byteArrayOf(1, 2, 0, 3, 4)), width = 2, height = 2, rowStride = 3)
        assertEquals(listOf<Byte>(1, 2, 0, 3, 4), picture.pixels.toList())
        assertEquals(3, picture.rowStride)
    }

    @Test
    fun `colours become shades of grey, and transparent parts white`() {
        val bitmap = Bitmap.createBitmap(5, 1, Bitmap.Config.ARGB_8888)
        listOf(Color.BLACK, Color.WHITE, Color.GREEN, Color.TRANSPARENT, Color.RED)
            .forEachIndexed { x, colour -> bitmap.setPixel(x, 0, colour) }
        assertEquals(listOf(0, 255, 149, 255, 76), bitmap.toGreyPicture().pixels.map { it.toInt() and 0xFF })
    }

    @Test
    fun `a large picture becomes smaller`() {
        assertEquals(Size(2048, 1024), Size(8000, 4000).within(2048))
        assertEquals(Size(1, 2048), Size(1, 9000).within(2048))
        assertEquals(Size(300, 200), Size(300, 200).within(2048))
    }

    @Test
    fun `a file that is no image, or does not exist, is no picture`() = runTest {
        val text = File(context.cacheDir, "text").apply { writeText("no image") }
        assertNull(context.contentResolver.greyPicture(Uri.fromFile(text)))
        assertNull(context.contentResolver.greyPicture(Uri.fromFile(File("/missing"))))
    }

    private companion object {
        const val URI = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"
    }
}
