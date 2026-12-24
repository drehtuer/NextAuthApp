package de.drehtuer.nextauth.qr

import android.util.Size
import androidx.compose.ui.graphics.Matrix
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SeenPictureTest {
    @Test
    fun `finds the place in the view, which shows the picture turned and cut off`() {
        // The view of 300 x 300 shows the middle of a picture with 800 x 600 pixels, turned and half as big.
        val viewToSurface = Matrix().apply {
            translate(x = 100f, y = 600f)
            scale(x = 2f, y = 2f)
            rotateZ(-90f)
        }
        val before = viewToSurface.values.copyOf()
        val corners = listOf(PicturePoint(200f, 150f), PicturePoint(50f, 300f), PicturePoint(350f, 0f))
        val picture = SeenPicture(listOf(FoundCode("text", corners)), Size(400, 300))

        val code = picture.codesInView(Size(800, 600), viewToSurface).single()
        assertEquals("text", code.text)
        val expected = listOf(PicturePoint(150f, 150f), PicturePoint(0f, 0f), PicturePoint(300f, 300f))
        for ((point, place) in expected.zip(code.corners)) {
            assertEquals(point.x, place.x, 0.01f)
            assertEquals(point.y, place.y, 0.01f)
        }
        assertEquals(before.toList(), viewToSurface.values.toList())
    }
}
