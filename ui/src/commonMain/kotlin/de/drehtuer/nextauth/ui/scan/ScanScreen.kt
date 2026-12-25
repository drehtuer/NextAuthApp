package de.drehtuer.nextauth.ui.scan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.MainButton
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
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun ScanScreen(model: ScanModel, platform: Platform, onBack: () -> Unit, onType: () -> Unit) {
    // With an image, the camera may not be needed at all.
    CameraRequest(model.camera, platform, isNeeded = !model.isBusy && !model.isImageUnusable)
    ScreenFrame("Scan a QR code", onBack) {
        CameraView(model.camera, platform, "Choose an image, or type the key.", model::choose) { isHighlighted ->
            Hint(
                model,
                when (isHighlighted) {
                    null -> null
                    true -> "Tap the highlighted code you want to use."
                    false -> "Point the camera at the QR code that the website shows."
                },
            )
        }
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
