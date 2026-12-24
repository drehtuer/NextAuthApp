package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.otp.groupedForReading
import de.drehtuer.nextauth.domain.vault.EntryContent

/** High enough for a code with its action, so that the list does not move when one appears. */
private val ROW_HEIGHT = 96.dp

/** An entry of the list, with its [code] if this is revealed. */
@Composable
internal fun EntryRow(
    content: EntryContent,
    code: CurrentCode?,
    isCopied: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onDetails: () -> Unit,
) {
    val hasCode = content.parameters != null
    val action = if (code == null) "Show the code" else "Hide the code"
    Row(Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = ROW_HEIGHT)
                .clickable(hasCode, onClickLabel = action, onClick = onToggle)
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
                // Read as one, and without being announced while the time goes on.
                .clearAndSetSemantics { contentDescription = spokenText(content, code) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Names(content, Modifier.weight(1f))
            if (code != null) CodeWithCountdown(code)
            if (!hasCode) Text("No code", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (code != null) {
            TextButton(onCopy) {
                Text(
                    if (isCopied) "Copied" else "Copy",
                    if (isCopied) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                )
            }
        }
        TextButton(
            onDetails,
            Modifier.widthIn(min = 48.dp).semantics { contentDescription = "Details of ${content.name}" },
        ) { Text("⋮", Modifier.clearAndSetSemantics {}) }
    }
}

@Composable
private fun Names(content: EntryContent, modifier: Modifier) {
    Column(modifier) {
        val names = listOf(content.provider, content.account).filter { it.isNotEmpty() }
        names.forEachIndexed { index, name ->
            Text(
                name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.run { if (index == 0) titleLarge else bodyMedium },
            )
        }
    }
}

/** When the code is about to change, the remaining seconds appear, so that this is visible without colours. */
@Composable
private fun CodeWithCountdown(code: CurrentCode) {
    val color = MaterialTheme.colorScheme.run { if (code.validity.expiresSoon) error else primary }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            groupedForReading(code.digits),
            maxLines = 1,
            // Digits of equal width, so that the code does not move when it changes.
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (code.validity.expiresSoon) {
                Text("${code.validity.seconds} s left", color = color, fontWeight = FontWeight.Bold)
            }
            CountdownCircle(code.validity, color)
        }
    }
}

@Composable
private fun CountdownCircle(validity: CodeValidity, color: Color) {
    val background = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.size(20.dp)) {
        drawCircle(background)
        drawArc(color, startAngle = -90f, sweepAngle = 360f * validity.fraction, useCenter = true)
    }
}

/** What a screen reader says for the entry. It spells the digits of the code. */
internal fun spokenText(content: EntryContent, code: CurrentCode?): String = listOfNotNull(
    content.provider.ifEmpty { null },
    content.account.ifEmpty { null },
    "no code".takeIf { content.parameters == null },
    code?.digits?.toList()?.joinToString(" "),
    code?.validity?.seconds?.let { if (it == 1) "1 second left" else "$it seconds left" },
).joinToString(", ")
