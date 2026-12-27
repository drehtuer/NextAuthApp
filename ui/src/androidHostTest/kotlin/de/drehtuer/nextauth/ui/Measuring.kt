package de.drehtuer.nextauth.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal val SemanticsNodeInteraction.box get() = getUnclippedBoundsInRoot()

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.title(text: String) = onNode(isHeading() and hasText(text)).box

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.labelled(text: String) = onNodeWithContentDescription(text, substring = true).box

internal fun assertGap(expected: Dp, actual: Dp) = assertTrue(abs((expected - actual).value) < 1f, "$actual")

/** The colour that is drawn at a place in the node. Android's own way to take a picture shows only the window. */
@OptIn(ExperimentalTestApi::class)
internal fun SemanticsNodeInteraction.colorAt(x: Int, y: Int): Color {
    val node = fetchSemanticsNode()
    val view = (node.root as ViewRootForTest).view
    val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(picture))
    return Color(picture.getPixel(node.positionInRoot.x.toInt() + x, node.positionInRoot.y.toInt() + y))
}
