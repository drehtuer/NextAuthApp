package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_scan

/** Asks once for the camera as soon as it [is needed][isNeeded]. */
@Composable
internal fun CameraRequest(camera: CameraModel, platform: Platform, isNeeded: Boolean) {
    val access by platform.cameraAccess.collectAsState()
    LaunchedEffect(camera, isNeeded) {
        if (!isNeeded || camera.hasAsked) return@LaunchedEffect
        camera.hasAsked = true
        if (access != CameraAccess.ALLOWED) platform.requestCamera()
    }
}

/**
 * The picture of the camera, or why there is none.
 *
 * @param otherWay what the user can do if the camera does not work
 * @param onChoose is called with the code that the user taps
 * @param hint stands below, and knows whether a code is highlighted, or null if there is no picture
 */
@Composable
internal fun CameraView(
    camera: CameraModel,
    platform: Platform,
    otherWay: String,
    onChoose: (FoundCode) -> Unit,
    hint: @Composable (Boolean?) -> Unit,
) {
    val access by platform.cameraAccess.collectAsState()
    when (access) {
        CameraAccess.OPEN -> Unit
        CameraAccess.ALLOWED -> {
            CameraPicture(camera, platform, onChoose, hint)
            return
        }
        CameraAccess.DENIED -> LargeCard(
            Res.drawable.ic_scan,
            Notice(
                "NextAuth may not use the camera",
                "Allow it in Android’s settings under Permissions, Camera. The camera is only used on this screen, " +
                    "and no picture is stored.",
            ),
        ) { MainButton("Open the settings", Modifier, onClick = platform::openAppSettings) }
        CameraAccess.BROKEN -> LargeCard(Res.drawable.ic_scan, Notice("The camera does not work", otherWay))
    }
    hint(null)
}

@Composable
private fun CameraPicture(
    camera: CameraModel,
    platform: Platform,
    onChoose: (FoundCode) -> Unit,
    hint: @Composable (Boolean?) -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shown = camera.codes.shownIn(size)
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge).onSizeChanged { size = it },
    ) {
        val name = Modifier.semantics { contentDescription = "Camera picture" }
        platform.Camera(camera::seen, Modifier.matchParentSize().then(name))
        CodeHighlights(shown, onChoose, Modifier.matchParentSize())
    }
    hint(shown.isNotEmpty())
}
