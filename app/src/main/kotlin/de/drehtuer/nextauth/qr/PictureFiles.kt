package de.drehtuer.nextauth.qr

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Size
import de.drehtuer.nextauth.domain.qr.GreyPicture
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Large enough for the QR code in a photo, and small enough for the memory. */
private const val MAX_SIDE = 2048

/** Reads the image at [uri], or null if it cannot be read as one. */
suspend fun ContentResolver.greyPicture(uri: Uri): GreyPicture? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(this@greyPicture, uri)) { decoder, info, _ ->
            // The pixels of a bitmap in the memory of the graphics chip cannot be read.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            info.size.within(MAX_SIDE).let { decoder.setTargetSize(it.width, it.height) }
        }.toGreyPicture()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        // The permission for the image is gone, for example after a restart of the app.
        null
    }
}

/** This size, made smaller if a side is longer than [maxSide]. The proportions stay the same. */
internal fun Size.within(maxSide: Int): Size {
    val longest = max(width, height)
    if (longest <= maxSide) return this
    return Size(max(1, width * maxSide / longest), max(1, height * maxSide / longest))
}

internal fun Bitmap.toGreyPicture(): GreyPicture {
    val colours = IntArray(width * height)
    getPixels(colours, 0, width, 0, 0, width, height)
    return GreyPicture(width, height, ByteArray(colours.size) { greyOf(colours[it]).toByte() })
}

/** From black (0) to white (255). What is transparent appears on a white ground. */
@Suppress("MagicNumber") // The weights of the colours for the eye, in thousandths.
private fun greyOf(colour: Int): Int {
    val grey = (299 * Color.red(colour) + 587 * Color.green(colour) + 114 * Color.blue(colour)) / 1000
    val alpha = Color.alpha(colour)
    return (grey * alpha + 255 * (255 - alpha)) / 255
}
