package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import de.drehtuer.nextauth.domain.qr.FoundCode

/** The smallest area that is easy to hit. */
private val TOUCH_SIZE = 48.dp
private val LINE_WIDTH = 4.dp
private const val FILL_ALPHA = 0.3f

/** The codes whose middle is in a view of this [size]. The camera sees more than the view shows. */
internal fun List<FoundCode>.shownIn(size: IntSize): List<FoundCode> {
    val view = Rect(Offset.Zero, size.toSize())
    return filter { code -> code.bounds?.let { view.contains(it.center) } == true }
}

/** Marks the [codes], whose corners are pixels of this view, and calls [onChoose] with the one that the user taps. */
@Composable
internal fun CodeHighlights(codes: List<FoundCode>, onChoose: (FoundCode) -> Unit, modifier: Modifier) =
    Box(modifier.clipToBounds()) {
        val color = MaterialTheme.colorScheme.primary
        Canvas(Modifier.matchParentSize()) {
            for (code in codes) {
                val outline = code.outline()
                drawPath(outline, color, alpha = FILL_ALPHA)
                drawPath(outline, color, style = Stroke(LINE_WIDTH.toPx(), join = StrokeJoin.Round))
            }
        }
        for (code in codes) key(code.text) { code.bounds?.let { TouchArea(it) { onChoose(code) } } }
    }

@Composable
private fun TouchArea(bounds: Rect, onClick: () -> Unit) = with(LocalDensity.current) {
    val size = Size(maxOf(bounds.width, TOUCH_SIZE.toPx()), maxOf(bounds.height, TOUCH_SIZE.toPx()))
    val corner = bounds.center - Offset(size.width / 2, size.height / 2)
    Box(
        Modifier.offset { corner.round() }
            .size(size.toDpSize())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Use this QR code" },
    )
}

/** The upright rectangle around the code, or null if its place is not known. */
private val FoundCode.bounds: Rect?
    get() = if (corners.isEmpty()) {
        null
    } else {
        Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
    }

private fun FoundCode.outline() = Path().apply {
    corners.forEachIndexed { index, corner ->
        if (index == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
    }
    close()
}
