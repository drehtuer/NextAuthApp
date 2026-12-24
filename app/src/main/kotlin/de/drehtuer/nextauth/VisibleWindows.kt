package de.drehtuer.nextauth

/**
 * Notices when the user leaves the app and returns. When Android replaces the window of the app, it starts the new one
 * before it stops the old one, so that stopping one does not mean that the app is gone.
 */
class VisibleWindows(private val onReturned: () -> Unit, private val onLeft: () -> Unit) {
    private var count = 0

    fun started() {
        count++
        if (count == 1) onReturned()
    }

    /** @param isRecreated whether the same window comes back at once, because the phone was turned */
    fun stopped(isRecreated: Boolean) {
        count--
        if (count == 0 && !isRecreated) onLeft()
    }
}
