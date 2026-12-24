package de.drehtuer.nextauth.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Size
import androidx.test.core.app.ApplicationProvider
import java.io.File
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

    private fun file(bitmap: Bitmap): Uri = File(context.cacheDir, "picture.png").run {
        outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Uri.fromFile(this)
    }

    @Test
    fun `reads the QR code of a screenshot`() = runTest {
        val pattern = assertNotNull(codes.create(URI))
        val scale = 5
        val margin = 40
        val side = pattern.size * scale + 2 * margin
        val bitmap = Bitmap.createBitmap(side, side + 100, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        for (x in 0..<pattern.size * scale) {
            for (y in 0..<pattern.size * scale) {
                if (pattern.isDark(x / scale, y / scale)) bitmap.setPixel(x + margin, y + margin, Color.BLUE)
            }
        }
        val picture = assertNotNull(context.contentResolver.greyPicture(file(bitmap)))
        assertEquals(side to side + 100, picture.width to picture.height)
        assertEquals(listOf(URI), codes.read(picture))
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
