package de.drehtuer.nextauth.ui.common

/**
 * A file that the user has chosen outside the app.
 *
 * @param read its content, or null if it cannot be read
 */
class PickedFile(val name: String, val read: suspend () -> ByteArray?)
