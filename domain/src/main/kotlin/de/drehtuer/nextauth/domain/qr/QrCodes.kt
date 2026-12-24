package de.drehtuer.nextauth.domain.qr

/**
 * A picture in shades of grey, with one byte for each pixel from black (0) to white (255).
 *
 * @property rowStride the distance between the beginnings of two rows, which can be more than the [width]
 */
class GreyPicture(val width: Int, val height: Int, val pixels: ByteArray, val rowStride: Int = width) {
    init {
        require(width > 0 && height > 0 && rowStride >= width) { "The picture has no valid size" }
        require(pixels.size >= rowStride * (height - 1) + width) { "The picture has too few pixels" }
    }
}

/** The squares of a QR code without its margin. The text form does not contain them, since they can be a key. */
class QrPattern(val size: Int, private val dark: BooleanArray) {
    init {
        require(dark.size == size * size) { "A QR code is a square" }
    }

    fun isDark(column: Int, row: Int): Boolean = dark[row * size + column]

    override fun toString(): String = "QrPattern($size)"
}

/** Reads and creates QR codes. */
interface QrCodes {
    /** All QR codes in [picture], each text once. Empty if there is none. */
    fun read(picture: GreyPicture): List<FoundCode>

    /** The QR code of [text], or null if it is too long for one. */
    fun create(text: String): QrPattern?
}
