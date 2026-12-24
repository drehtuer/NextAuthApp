package de.drehtuer.nextauth.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.WriterException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import de.drehtuer.nextauth.domain.qr.GreyPicture
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.qr.QrPattern

/** QR codes with ZXing. It tries the usual dark code on a light ground first, and then the opposite. */
class ZxingQrCodes : QrCodes {
    override fun read(picture: GreyPicture): List<String> {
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

    private fun read(picture: BinaryBitmap): List<String> = try {
        QRCodeMultiReader().decodeMultiple(picture, HINTS).map { it.text }.distinct()
    } catch (_: NotFoundException) {
        emptyList()
    }

    private companion object {
        const val DARK: Byte = 1
        val HINTS = mapOf(DecodeHintType.TRY_HARDER to true)
    }
}
