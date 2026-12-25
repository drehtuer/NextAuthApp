package de.drehtuer.nextauth

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.qr.QrCamera
import de.drehtuer.nextauth.qr.greyPicture
import de.drehtuer.nextauth.storage.pickedFile
import de.drehtuer.nextauth.storage.pickedTarget
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.scan.CameraAccess
import de.drehtuer.nextauth.ui.scan.PickedImage
import de.drehtuer.nextauth.ui.scan.together
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the screens need of Android. It has to be created together with the [activity], so that answers also arrive if
 * Android has ended the app meanwhile.
 */
class PhonePlatform(private val activity: ComponentActivity, private val objects: () -> AppObjects) : Platform {
    private val access = MutableStateFlow(CameraAccess.OPEN)
    override val cameraAccess: StateFlow<CameraAccess> get() = access

    private val vaultFilePicker = activity.registerForActivityResult(OpenDocument()) { uri ->
        val resolver = activity.applicationContext.contentResolver
        if (uri != null) objects().run { scope.launch { app.vaultFileChosen(resolver.pickedFile(uri)) } }
    }

    // KeePass files have no type that the system knows, and with a known one it would add another ending to the name.
    private val copyPicker = activity.registerForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        val resolver = activity.applicationContext.contentResolver
        if (uri != null) objects().run { scope.launch { app.copyTargetChosen(resolver.pickedTarget(uri)) } }
    }

    // The system's picker gives the app only the chosen images.
    private val imagePicker = activity.registerForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) imagesChosen(listOf(uri))
    }
    private val imagesPicker = activity.registerForActivityResult(PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) imagesChosen(uris)
    }

    private fun imagesChosen(uris: List<Uri>) = objects().run {
        val resolver = activity.applicationContext.contentResolver
        val images = uris.map<Uri, PickedImage> { uri ->
            {
                val picture = resolver.greyPicture(uri)
                withContext(Dispatchers.Default) { picture?.let(qrCodes::read)?.map { it.text } }
            }
        }
        app.imageChosen(images.together())
    }

    private val cameraRequest = activity.registerForActivityResult(RequestPermission()) { isAllowed ->
        access.value = if (isAllowed) CameraAccess.ALLOWED else CameraAccess.DENIED
    }

    /** To be called when the app is in front again, because the user can change the permission in the settings. */
    fun checkCamera() {
        val isAllowed = activity.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (isAllowed) {
            access.value = CameraAccess.ALLOWED
        } else if (access.value == CameraAccess.ALLOWED) {
            access.value = CameraAccess.DENIED
        }
    }

    override fun requestCamera() = cameraRequest.launch(Manifest.permission.CAMERA)

    override fun openAppSettings() = activity.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
    )

    override fun openLink(link: String) = try {
        activity.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        // Without a browser there is nothing to open it with.
    }

    @Composable
    override fun Camera(onCodes: (List<FoundCode>) -> Unit, modifier: Modifier) =
        QrCamera(objects().qrCodes, onCodes, onFailed = { access.value = CameraAccess.BROKEN }, modifier)

    // KeePass files have no type of their own that all apps know.
    override fun pickVaultFile() = vaultFilePicker.launch(arrayOf("*/*"))

    override fun saveCopy(name: String) = copyPicker.launch(name)

    override val version: String
        get() = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName.orEmpty()

    override fun pickImage() = imagePicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))

    override fun pickImages() = imagesPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))

    override fun copySecret(text: String) = copySensitive(activity, text)
}
