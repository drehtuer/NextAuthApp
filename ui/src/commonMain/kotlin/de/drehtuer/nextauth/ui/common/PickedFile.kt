package de.drehtuer.nextauth.ui.common

/**
 * A file that the user has chosen outside the app.
 *
 * @param read its content, or null if it cannot be read
 */
class PickedFile(val name: String, val read: suspend () -> ByteArray?)

/**
 * A new file at the place that the user has chosen outside the app.
 *
 * @param write stores the content, or returns false if this failed
 */
class PickedTarget(val name: String, val write: suspend (ByteArray) -> Boolean)
