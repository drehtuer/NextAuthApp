package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import org.jetbrains.compose.resources.DrawableResource

private fun Modifier.asHighAsAllButtons() = heightIn(min = 48.dp)

@Composable
private fun ColorScheme.filled(background: Color, foreground: Color) =
    ButtonDefaults.buttonColors(background, foreground, surfaceContainerHigh, onSurfaceVariant)

/** What the screen is for. There is one such button on a screen. While [isBusy], it says so and cannot be pressed. */
@Composable
internal fun MainButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: DrawableResource? = null,
    isEnabled: Boolean = true,
    isBusy: Boolean = false,
    onClick: () -> Unit,
) = Button(
    onClick,
    modifier.asHighAsAllButtons(),
    enabled = isEnabled && !isBusy,
    colors = MaterialTheme.colorScheme.run { filled(primary, onPrimary) },
) {
    if (isBusy) Running() else Content(text, icon)
}

@Composable
private fun Running() = CircularProgressIndicator(
    Modifier.size(24.dp).semantics {
        contentDescription = "Please wait"
        liveRegion = LiveRegionMode.Polite
    },
    strokeWidth = 3.dp,
)

/** Another way to do what the main button does. */
@Composable
internal fun TonalButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: DrawableResource? = null,
    onClick: () -> Unit,
) = Button(
    onClick,
    modifier.asHighAsAllButtons(),
    colors = MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(primaryContainer, onPrimaryContainer) },
) { Content(text, icon) }

/** Something less important, or something that needs a thought before. */
@Composable
internal fun EdgeButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: DrawableResource? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) = OutlinedButton(
    onClick,
    modifier.asHighAsAllButtons(),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    border = BorderStroke(
        1.dp,
        if (color ==
            MaterialTheme.colorScheme.primary
        ) {
            MaterialTheme.colorScheme.outline
        } else {
            color
        },
    ),
) { Content(text, icon) }

/** Something that is rarely needed. */
@Composable
internal fun PlainButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: DrawableResource? = null,
    onClick: () -> Unit,
) = TextButton(onClick, modifier.asHighAsAllButtons()) { Content(text, icon) }

/** Deletes or discards something for good. */
@Composable
internal fun DangerButton(text: String, isEnabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick,
    Modifier.asHighAsAllButtons(),
    isEnabled,
    colors = MaterialTheme.colorScheme.run { filled(error, onError) },
) { Content(text, icon = null) }

@Composable
private fun Content(text: String, icon: DrawableResource?) {
    if (icon != null) {
        SilentIcon(icon, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    CenteredText(text)
}

/** A text of several lines asks for the whole width. This one takes only what it fills, so the icon stays beside it. */
@Composable
private fun CenteredText(text: String) {
    val lines = remember { arrayOfNulls<TextLayoutResult>(1) }
    Text(
        text,
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val width = lines[0]?.widthOfLines() ?: placeable.width
            layout(width, placeable.height) { placeable.place((width - placeable.width) / 2, 0) }
        },
        textAlign = TextAlign.Center,
        onTextLayout = { lines[0] = it },
    )
}

private fun TextLayoutResult.widthOfLines(): Int =
    ceil((0..<lineCount).maxOf { getLineRight(it) - getLineLeft(it) }).toInt().coerceAtMost(size.width)
