package de.drehtuer.nextauth.ui.common

/** Why something could not be saved on this phone. */
internal fun storageProblemText(isStorageFull: Boolean): String = if (isStorageFull) {
    "The phone’s storage is full. Free some space and try again."
} else {
    "The phone could not write the file. Try again."
}
