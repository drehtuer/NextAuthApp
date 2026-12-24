package de.drehtuer.nextauth.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ResultPoint
import com.google.zxing.WriterException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.detector.FinderPattern
import com.google.zxing.qrcode.encoder.Encoder
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.GreyPicture
import de.drehtuer.nextauth.domain.qr.PicturePoint
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.qr.QrPattern
import kotlin.math.hypot

/** From the middle of one of the three big squares to the edge of the code, and one more as a margin. */
private const val EDGE_MODULES = 4.5f

/** QR codes with ZXing. It tries the usual dark code on a light ground first, and then the opposite. */
class ZxingQrCodes : QrCodes {
    override fun read(picture: GreyPicture): List<FoundCode> {
        val source = picture.run {
            PlanarYUVLuminanceSource(pixels, rowStride, height, 0, 0, width, height, false)
        }
        return sequenceOf(source, source.invert())
            .flatMap { sequenceOf(HybridBinarizer(it), GlobalHistogramBinarizer(it)) }
            .map { read(BinaryBitmap(it)) }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    }

    override fun create(text: String): QrPattern? = try {
        val matrix = Encoder.encode(text, ErrorCorrectionLevel.M).matrix
        QrPattern(
            matrix.width,
            BooleanArray(matrix.width * matrix.height) { index ->
                matrix.get(index % matrix.width, index / matrix.width) == DARK
            },
        )
    } catch (_: WriterException) {
        null
    }

    private fun read(picture: BinaryBitmap): List<FoundCode> = try {
        QRCodeMultiReader().decodeMultiple(picture, HINTS)
            .map { FoundCode(it.text, corners(it.resultPoints)) }
            .distinctBy { it.text }
    } catch (_: NotFoundException) {
        emptyList()
    }

    private companion object {
        const val DARK: Byte = 1
        val HINTS = mapOf(DecodeHintType.TRY_HARDER to true)
    }
}

/**
 * The corners of a QR code. ZXing gives the middles of its three big squares, first the one at the bottom left, then at
 * the top left and the top right. It gives none for a text that is spread over several codes.
 */
internal fun corners(points: Array<out ResultPoint?>): List<PicturePoint> {
    val squares = points.filterIsInstance<FinderPattern>()
    val bottomLeft = squares.getOrNull(0)
    val topLeft = squares.getOrNull(1)
    val topRight = squares.getOrNull(2)
    if (bottomLeft == null || topLeft == null || topRight == null) return emptyList()
    val edge = EDGE_MODULES * squares.map { it.estimatedModuleSize }.average().toFloat()
    val right = direction(topLeft, topRight, edge)
    val down = direction(topLeft, bottomLeft, edge)
    fun corner(x: Float, y: Float, toRight: Int, toBottom: Int) =
        PicturePoint(x + toRight * right.x + toBottom * down.x, y + toRight * right.y + toBottom * down.y)
    return listOf(
        corner(topLeft.x, topLeft.y, -1, -1),
        corner(topRight.x, topRight.y, 1, -1),
        corner(topRight.x + bottomLeft.x - topLeft.x, topRight.y + bottomLeft.y - topLeft.y, 1, 1),
        corner(bottomLeft.x, bottomLeft.y, -1, 1),
    )
}

/** The way of the given [length] from one point towards another. */
private fun direction(from: ResultPoint, to: ResultPoint, length: Float): PicturePoint {
    val x = to.x - from.x
    val y = to.y - from.y
    val scale = length / hypot(x, y)
    return PicturePoint(x * scale, y * scale)
}
