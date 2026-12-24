package de.drehtuer.nextauth.domain.qr

/** A place in a picture, counted from its top left corner. */
data class PicturePoint(val x: Float, val y: Float)

/**
 * A QR code in a picture. The text form leaves out the [text], since it can contain a key.
 *
 * @property corners the four corners in their order around the code, or none if its place is not known
 */
data class FoundCode(val text: String, val corners: List<PicturePoint>) {
    /** The same code with its place in another picture or view. */
    fun moved(move: (PicturePoint) -> PicturePoint): FoundCode = copy(corners = corners.map(move))

    override fun toString(): String = "FoundCode(corners=$corners)"
}
