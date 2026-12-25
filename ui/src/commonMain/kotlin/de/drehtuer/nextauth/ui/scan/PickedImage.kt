package de.drehtuer.nextauth.ui.scan

/** The texts of the QR codes in the images that the user has chosen, or null if they cannot be read. */
typealias PickedImage = suspend () -> List<String>?

/** All of these images as one. Those that cannot be read do not matter as long as there is another one. */
fun List<PickedImage>.together(): PickedImage = {
    val texts = mapNotNull { it() }
    texts.flatten().takeIf { texts.isNotEmpty() }
}

/** The model of a screen that reads images. */
fun interface ImageReader {
    fun read(image: PickedImage)
}
