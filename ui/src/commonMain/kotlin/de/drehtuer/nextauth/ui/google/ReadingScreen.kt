package de.drehtuer.nextauth.ui.google

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.google.CollectedExport
import de.drehtuer.nextauth.domain.google.ExportProblem
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.InfoBanner
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_image
import de.drehtuer.nextauth.ui.icons.ic_scan
import de.drehtuer.nextauth.ui.scan.CameraAccess
import de.drehtuer.nextauth.ui.scan.CameraRequest
import de.drehtuer.nextauth.ui.scan.CameraView
import de.drehtuer.nextauth.ui.scan.notice

/** Reads the codes one after the other. The [export] is null until there is the first one. */
@Composable
internal fun ReadingScreen(model: ImportModel, export: CollectedExport?, platform: Platform, onBack: () -> Unit) {
    val access by platform.cameraAccess.collectAsState()
    // Who chooses images need not allow the camera.
    val usesCamera = model.isScanning || access == CameraAccess.ALLOWED
    CameraRequest(model.camera, platform, isNeeded = usesCamera)
    ScreenFrame(
        IMPORT,
        onBack,
        bottom = {
            if (export != null) {
                PlainButton("Go on with ${codesText(export.read)}") {
                    model.question = ImportQuestion.WITHOUT_MISSING
                }
            }
        },
    ) {
        if (usesCamera) {
            CameraView(
                model.camera,
                platform,
                "Choose images of the codes.",
                { model.use(listOf(it.text)) },
            ) { isHighlighted -> Progress(model, export, hasPicture = isHighlighted != null) }
        } else {
            Progress(model, export, hasPicture = false)
        }
        if (!usesCamera) EdgeButton(SCAN_CODES, icon = Res.drawable.ic_scan, onClick = model::scan)
        EdgeButton(CHOOSE_IMAGES, icon = Res.drawable.ic_image, onClick = platform::pickImages)
    }
    if (model.question == ImportQuestion.WITHOUT_MISSING && export != null) MissingQuestion(model, export)
}

/** How many codes were read, and what is wrong with the last one, or else what to do next. */
@Composable
private fun Progress(model: ImportModel, export: CollectedExport?, hasPicture: Boolean) {
    Column(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(8.dp)) {
        if (export != null) {
            Text("${export.read} of ${export.count} codes read", style = MaterialTheme.typography.titleMedium)
            Bars(export.read, export.count)
        }
        if (model.reading.problem == null && model.imageProblem == null && (hasPicture || export != null)) {
            Text(
                when {
                    !hasPicture -> "Choose images of the other codes. The order does not matter."
                    export == null -> "Point the camera at a code of the export."
                    else -> "Tap the next code. The order does not matter."
                },
                Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    ReadingProblem(model)
}

/** One bar for each code. They stay visible if there are very many. */
@Composable
private fun Bars(read: Int, count: Int) {
    val colors = MaterialTheme.colorScheme
    Canvas(
        Modifier.fillMaxWidth().height(8.dp).semantics {
            contentDescription = "$read of $count read"
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        val gap = minOf(6.dp.toPx(), size.width / count / 4)
        val width = (size.width - gap * (count - 1)) / count
        repeat(count) {
            drawRoundRect(
                if (it < read) colors.primary else colors.outlineVariant,
                Offset(it * (width + gap), 0f),
                Size(width, size.height),
                CornerRadius(size.height / 2),
            )
        }
    }
}

/** What is wrong with the last code or image. Read aloud, because the user looks at the other phone. */
@Composable
internal fun ReadingProblem(model: ImportModel) {
    val export = model.reading.export
    val problem = model.reading.problem
    val image = model.imageProblem
    if (problem == null && image == null) return
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        when {
            image != null -> WarningBanner(image.notice)
            problem == ExportProblem.NOT_AN_EXPORT -> WarningBanner(problem.notice(missing = 0))
            problem != null && export != null -> InfoBanner(problem.notice(export.count - export.read))
        }
    }
}

@Composable
private fun MissingQuestion(model: ImportModel, export: CollectedExport) {
    val notice = missingNotice(export)
    val isOne = export.count - export.read == 1
    Question(
        notice.title,
        if (isOne) "Scan it" else "Scan them",
        {
            model.question = null
        },
        confirm = {
            PlainButton(if (isOne) "Go on without it" else "Go on without them", Modifier, onClick = model::goOn)
        },
        isCancelMain = true,
    ) { Text(notice.text) }
}
