package de.drehtuer.nextauth.qr

import android.graphics.Bitmap
import android.graphics.Color
import java.io.File

/** Writes a picture with the QR code of [text] to [file], as in a screenshot. */
fun qrImage(text: String, file: File) {
    val pattern = checkNotNull(ZxingQrCodes().create(text))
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
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
