package de.drehtuer.nextauth.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.ui.scan.CameraAccess
import kotlinx.coroutines.flow.StateFlow

/** What only the platform can do for the screens. */
interface Platform {
    /** Lets the user choose a KeePass file. The answer goes to [AppModel.vaultFileChosen]. */
    fun pickVaultFile()

    /** Whether the app can use the camera. The user can change this at any time. */
    val cameraAccess: StateFlow<CameraAccess>

    /** Asks the user for the camera, unless the system no longer does. */
    fun requestCamera()

    /** Opens the page of this app in the settings of the system. */
    fun openAppSettings()

    /**
     * Shows what the camera sees, and calls [onCodes] for each picture with all QR codes in it. Their corners are
     * pixels of this view.
     */
    @Composable
    fun Camera(onCodes: (List<FoundCode>) -> Unit, modifier: Modifier)

    /** Opens the web address [link] in the browser. */
    fun openLink(link: String)

    /** Lets the user choose a place for a copy called [name]. The answer goes to [AppModel.copyTargetChosen]. */
    fun saveCopy(name: String)

    /** The version of the app. */
    val version: String

    /** Lets the user choose an image. The answer goes to [AppModel.imageChosen]. */
    fun pickImage()

    /** Lets the user choose several images. The answer goes to [AppModel.imageChosen], as if it was one. */
    fun pickImages()

    /** Copies a code or key to the clipboard so that the system does not show it. */
    fun copySecret(text: String)
}
