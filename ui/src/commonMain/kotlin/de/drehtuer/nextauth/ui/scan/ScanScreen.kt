package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.entries.DuplicateQuestion
import de.drehtuer.nextauth.ui.entries.failureNotice
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_chevron_right
import de.drehtuer.nextauth.ui.icons.ic_image
import de.drehtuer.nextauth.ui.icons.ic_keyboard
import de.drehtuer.nextauth.ui.icons.ic_scan
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun ScanScreen(model: ScanModel, platform: Platform, onBack: () -> Unit, onType: () -> Unit) {
    val access by platform.cameraAccess.collectAsState()
    // With an image, the camera may not be needed at all.
    val needsCamera = !model.isBusy && !model.isImageUnusable
    LaunchedEffect(model, needsCamera) {
        if (!needsCamera || model.hasAskedForCamera) return@LaunchedEffect
        model.hasAskedForCamera = true
        if (access != CameraAccess.ALLOWED) platform.requestCamera()
    }
    ScreenFrame("Scan a QR code", onBack) {
        Camera(access, model, platform)
        model.adding.failure?.let { ProblemBanner(it.failureNotice, "Try again", model.adding::save) }
        RowGroup {
            Way(Res.drawable.ic_image, "Choose an image", platform::pickImage)
            HorizontalDivider(Modifier.padding(start = 56.dp))
            Way(Res.drawable.ic_keyboard, "Type the key", onType)
        }
    }
    DuplicateQuestion(model.adding)
    if (model.isImageUnusable) ImageQuestion(model, platform::pickImage)
}

@Composable
private fun Way(icon: DrawableResource, title: String, onClick: () -> Unit) =
    InfoRow(icon, title, modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        SilentIcon(Res.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

/** The image has no code. The user can take another one at once. */
@Composable
private fun ImageQuestion(model: ScanModel, onChoose: () -> Unit) {
    val notice = model.problem?.notice ?: return
    Question(
        notice.title,
        "Cancel",
        model::forgetProblem,
        confirm = {
            MainButton("Choose another image", Modifier) {
                model.forgetProblem()
                onChoose()
            }
        },
    ) { Text(notice.text) }
}

@Composable
private fun Camera(access: CameraAccess, model: ScanModel, platform: Platform) = when (access) {
    CameraAccess.OPEN -> Hint(model, instruction = null)
    CameraAccess.ALLOWED -> CameraPicture(model, platform)
    CameraAccess.DENIED -> {
        LargeCard(
            Res.drawable.ic_scan,
            Notice(
                "NextAuth may not use the camera",
                "Allow it in Android’s settings under Permissions, Camera. The camera is only used on this screen, " +
                    "and no picture is stored.",
            ),
        ) { MainButton("Open the settings", Modifier, onClick = platform::openAppSettings) }
        Hint(model, instruction = null)
    }
    CameraAccess.BROKEN -> {
        LargeCard(
            Res.drawable.ic_scan,
            Notice("The camera does not work", "Choose an image, or type the key."),
        )
        Hint(model, instruction = null)
    }
}

@Composable
private fun CameraPicture(model: ScanModel, platform: Platform) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shown = model.codes.shownIn(size)
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge).onSizeChanged { size = it },
    ) {
        platform.Camera(model::seen, Modifier.matchParentSize())
        CodeHighlights(shown, model::choose, Modifier.matchParentSize())
    }
    Hint(
        model,
        if (shown.isEmpty()) {
            "Point the camera at the QR code that the website shows."
        } else {
            "Tap the highlighted code you want to use."
        },
    )
}

/** What is wrong with the last code, or else the [instruction]. Read aloud, because the user looks at the QR code. */
@Composable
private fun Hint(model: ScanModel, instruction: String?) {
    val problem = model.problem.takeUnless { model.isImageUnusable }
    if (problem == null && instruction == null) return
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        if (problem != null) {
            WarningBanner(problem.notice)
        } else {
            Text(
                instruction.orEmpty(),
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                textAlign = TextAlign.Center,
                // Always two lines, so that nothing below moves while the user taps it.
                minLines = 2,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
