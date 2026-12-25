package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.otp.CodeValidity

private const val TRACK_ALPHA = 0.25f

/** A ring that empties until the code changes, at the end with the remaining seconds in it. */
@Composable
internal fun Countdown(validity: CodeValidity, color: Color) = Box(Modifier.size(40.dp), Alignment.Center) {
    Canvas(Modifier.matchParentSize()) {
        val line = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        val corner = Offset(line.width / 2, line.width / 2)
        val ring = Size(size.width - line.width, size.height - line.width)
        drawArc(color, 0f, 360f, useCenter = false, corner, ring, TRACK_ALPHA, line)
        // What is gone begins at the top and grows clockwise.
        val remaining = 360f * validity.fraction
        drawArc(color, 270f - remaining, remaining, useCenter = false, corner, ring, style = line)
    }
    if (validity.expiresSoon) {
        // The ring does not grow with the font, and neither does what is in it.
        val size = with(LocalDensity.current) { 16.dp.toSp() }
        Text("${validity.seconds}", color = color, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold)
    }
}
