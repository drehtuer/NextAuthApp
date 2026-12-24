package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.entries.DuplicateQuestion
import de.drehtuer.nextauth.ui.entries.failureText

@Composable
internal fun ScanScreen(model: ScanModel, platform: Platform, onBack: () -> Unit, onType: () -> Unit) {
    val access by platform.cameraAccess.collectAsState()
    LaunchedEffect(model) {
        if (access != CameraAccess.ALLOWED && !model.hasAskedForCamera) platform.requestCamera()
        model.hasAskedForCamera = true
    }
    ScreenFrame("Scan a QR code", onBack) {
        Camera(access, model, platform)
        // Read aloud, because it appears while the user looks at the QR code.
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            (model.adding.failure?.failureText ?: model.problem?.text)?.let { ProblemText(it) }
        }
        if (model.adding.failure != null) MainButton("Save again", model.isBusy, "Saving the entry", model.adding::save)
        OutlinedButton(platform::pickImage, Modifier.fillMaxWidth()) { Text("Choose an image with a QR code") }
        OutlinedButton(onType, Modifier.fillMaxWidth()) { Text("Type the key") }
    }
    DuplicateQuestion(model.adding)
}

@Composable
private fun Camera(access: CameraAccess, model: ScanModel, platform: Platform) = when (access) {
    CameraAccess.OPEN -> Unit
    CameraAccess.ALLOWED -> CameraPicture(model, platform)
    CameraAccess.DENIED -> {
        Text(
            "The app may not use the camera. You can allow it in the settings of Android, under Permissions. " +
                "Without it, choose an image or type the key.",
        )
        OutlinedButton(platform::openAppSettings, Modifier.fillMaxWidth()) { Text("Open the settings") }
    }
    CameraAccess.BROKEN -> Text("The camera cannot be used. Choose an image or type the key.")
}

@Composable
private fun CameraPicture(model: ScanModel, platform: Platform) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shown = model.codes.shownIn(size)
    // Always two lines, so that the picture does not move while the user taps it.
    Text(
        if (shown.isEmpty()) {
            "Point the camera at the QR code that the website shows."
        } else {
            "Tap the highlighted QR code to add it."
        },
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        minLines = 2,
    )
    Box(Modifier.fillMaxWidth().aspectRatio(1f).onSizeChanged { size = it }) {
        platform.Camera(model::seen, Modifier.matchParentSize())
        CodeHighlights(shown, model::choose, Modifier.matchParentSize())
    }
}
