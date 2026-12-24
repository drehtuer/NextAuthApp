package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.otp.Base32
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.qr.QrPattern
import de.drehtuer.nextauth.domain.vault.EntryContent

/** The empty squares around a QR code that a camera needs to find it. */
private const val MARGIN = 4
private const val KEY_GROUP = 4

/** To add the entry to another device. */
@Composable
internal fun KeyWithQrCode(content: EntryContent, parameters: OtpParameters, qrCodes: QrCodes) {
    val pattern = remember(content) {
        qrCodes.create(OtpAuthUri.write(OtpAccount(content.provider, content.account, parameters)))
    }
    Text("Key", style = MaterialTheme.typography.labelMedium)
    Text(
        Base32.encode(parameters.key.toByteArray()).chunked(KEY_GROUP).joinToString(" "),
        fontFamily = FontFamily.Monospace,
    )
    pattern?.let { QrCode(it) }
}

/** Always dark on a light ground, because not every camera app reads the opposite. */
@Composable
internal fun QrCode(pattern: QrPattern) {
    Canvas(Modifier.widthIn(max = 360.dp).aspectRatio(1f).semantics { contentDescription = "QR code with the key" }) {
        drawRect(Color.White)
        val side = size.width / (pattern.size + 2 * MARGIN)
        for (row in 0..<pattern.size) {
            for (column in 0..<pattern.size) {
                if (!pattern.isDark(column, row)) continue
                // Slightly larger, so that no light lines appear between the squares.
                drawRect(Color.Black, Offset((column + MARGIN) * side, (row + MARGIN) * side), Size(side + 1, side + 1))
            }
        }
    }
}
