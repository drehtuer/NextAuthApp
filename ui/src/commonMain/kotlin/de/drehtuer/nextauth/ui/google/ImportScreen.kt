package de.drehtuer.nextauth.ui.google

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SuccessCard
import de.drehtuer.nextauth.ui.common.TonalButton
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.entries.entriesText
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_image
import de.drehtuer.nextauth.ui.icons.ic_scan

internal const val IMPORT = "Import"
internal const val CHOOSE_IMAGES = "Choose images"
internal const val SCAN_CODES = "Scan the codes"

/** The import from Google Authenticator, which shows each of its steps on the whole screen. */
@Composable
internal fun ImportScreen(model: ImportModel, platform: Platform, onBack: () -> Unit) {
    val review = model.review
    val imported = model.imported
    val export = model.reading.export
    when {
        imported != null -> Result(imported, model::finish)
        review != null -> ReviewScreen(model, review, onBack)
        export != null || model.isScanning -> ReadingScreen(model, export, platform, onBack)
        else -> Explanation(model, platform, onBack)
    }
    if (model.question == ImportQuestion.STOP && export != null) {
        Question(
            "Stop the import?",
            "You have read ${codesText(export.read)}. Nothing has been imported yet.",
            "Stop",
            model::finish,
            { model.question = null },
            cancel = if (export.isComplete) "Go on" else "Go on reading",
        )
    }
}

@Composable
private fun Explanation(model: ImportModel, platform: Platform, onBack: () -> Unit) = ScreenFrame(
    IMPORT,
    onBack,
    bottom = {
        MainButton(SCAN_CODES, icon = Res.drawable.ic_scan, onClick = model::scan)
        TonalButton(CHOOSE_IMAGES, icon = Res.drawable.ic_image, onClick = platform::pickImages)
    },
) {
    ReadingProblem(model)
    Column(Modifier.padding(8.dp), Arrangement.spacedBy(16.dp)) {
        Text(
            "Bring your codes from Google Authenticator",
            Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Step(1, "Open Google Authenticator, on this or another phone.")
        Step(2, "In its menu, choose “Transfer accounts”, then “Export accounts”.")
        Step(3, "Scan the QR codes it shows, or take screenshots and choose them here.")
        Text(
            "With many accounts there are several codes. The order does not matter.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Step(number: Int, text: String) =
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp)) {
        Surface(
            Modifier.size(32.dp),
            CircleShape,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            // Like the letters in circles, it does not grow with the font.
            val size = with(LocalDensity.current) { 14.dp.toSp() }
            Row(Modifier, Arrangement.Center, Alignment.CenterVertically) {
                Text("$number", fontSize = size, lineHeight = size, textAlign = TextAlign.Center)
            }
        }
        Text(text, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
    }

@Composable
private fun Result(count: Int, onDone: () -> Unit) =
    ScreenFrame(IMPORT, bottom = { MainButton("Done", onClick = onDone) }) {
        SuccessCard(
            Notice(
                "${entriesText(count)} imported",
                if (count == 1) "It is saved in your vault." else "They are saved in your vault.",
            ),
        )
        WarningBanner(
            Notice(
                "Delete the exported images",
                "Everyone who has them can create your codes. Empty the trash of your gallery too.",
            ),
            Res.drawable.ic_image,
        )
        Text(
            "Check a few codes against Google Authenticator before you delete anything there.",
            Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
