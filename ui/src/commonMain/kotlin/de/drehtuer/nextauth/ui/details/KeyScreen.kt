package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.otp.Base32
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.qr.QrPattern
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.ui.common.DetailRow
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.entries.text
import de.drehtuer.nextauth.ui.entries.title
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_copy
import de.drehtuer.nextauth.ui.icons.ic_visible

/** The empty squares around a QR code that a camera needs to find it. */
private const val MARGIN = 4
private const val KEY_GROUP = 4

/** To add the entry to another device. */
@Composable
internal fun KeyScreen(
    content: EntryContent,
    parameters: OtpParameters,
    qrCodes: QrCodes,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
) = ScreenFrame("Key of ${content.title}", onClose, isClosed = true) {
    WarningBanner(Notice("Show this to nobody", "Whoever has it can create your codes."), Res.drawable.ic_visible)
    val pattern = remember(content) {
        qrCodes.create(OtpAuthUri.write(OtpAccount(content.provider, content.account, parameters)))
    }
    if (pattern != null) {
        Box(Modifier.fillMaxWidth(), Alignment.Center) { QrCode(pattern) }
        Text(
            "Scan it with the authenticator on your other device.",
            Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    RowGroup {
        val key = Base32.encode(parameters.key.toByteArray())
        DetailRow("Key", key.chunked(KEY_GROUP).joinToString(" ")) {
            IconAction(Res.drawable.ic_copy, "Copy the key", tint = MaterialTheme.colorScheme.primary) { onCopy(key) }
        }
        DetailRow("Settings", parameters.run { "${algorithm.text}, $digits digits, $period seconds" })
    }
}

/** Always dark on a light ground, because not every camera app reads the opposite. */
@Composable
internal fun QrCode(pattern: QrPattern) = Canvas(
    Modifier
        .widthIn(max = 288.dp)
        .aspectRatio(1f)
        .clip(MaterialTheme.shapes.large)
        .semantics { contentDescription = "QR code with the key" },
) {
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
