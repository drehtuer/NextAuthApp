package de.drehtuer.nextauth.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

    /** Shows what the camera sees, and calls [onCodes] with the texts of all QR codes in a picture. */
    @Composable
    fun Camera(onCodes: (List<String>) -> Unit, modifier: Modifier)

    /** Opens the web address [link] in the browser. */
    fun openLink(link: String)

    /** Lets the user choose an image. The answer goes to [AppModel.imageChosen]. */
    fun pickImage()

    /** Copies a [code] to the clipboard so that the system does not show it. */
    fun copyCode(code: String)
}
