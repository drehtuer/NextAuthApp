package de.drehtuer.nextauth.qr

import android.util.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint

/** The [codes] in a picture of the camera that has this [size]. */
class SeenPicture(private val codes: List<FoundCode>, private val size: Size) {
    /**
     * The codes with their places in the view.
     *
     * @param surface the size of the picture that is shown. It has the same content, but can have more or fewer pixels.
     * @param viewToSurface leads from the view to that picture, which is usually turned
     */
    fun codesInView(surface: Size, viewToSurface: Matrix): List<FoundCode> {
        val surfaceToView = Matrix(viewToSurface.values.copyOf()).apply { invert() }
        return codes.map { code ->
            code.moved {
                val inSurface = Offset(it.x * surface.width / size.width, it.y * surface.height / size.height)
                surfaceToView.map(inSurface).run { PicturePoint(x, y) }
            }
        }
    }
}
