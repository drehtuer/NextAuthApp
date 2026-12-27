package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource

private const val LARGE_FONT = 1.5f

/** Whether the user has chosen a font so large that decoration has to make room for the text. */
@Composable
internal fun isFontLarge(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT

/** A text that is cut off instead of using a second line. */
@Composable
internal fun OneLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) = Text(text, modifier, color, style = style, maxLines = 1, overflow = overflow)

/** The title of a part of the screen, with an [icon] before it if there is one. The content follows 8 dp below. */
@Composable
internal fun SectionTitle(text: String, icon: DrawableResource? = null) = Row(
    Modifier.padding(horizontal = 8.dp).semantics(mergeDescendants = true) { heading() },
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    if (icon != null) SilentIcon(icon, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
    Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
}

/** The first letter of [name] in a circle, which does not grow with the font. */
@Composable
internal fun LetterCircle(name: String) = Box(
    Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).clearAndSetSemantics {},
    Alignment.Center,
) {
    val size = with(LocalDensity.current) { 16.dp.toSp() }
    Text(
        firstLetter(name),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = size,
        lineHeight = size,
        fontWeight = FontWeight.Medium,
    )
}

/** The first character as a capital, also if it needs two chars, such as an emoji. */
internal fun firstLetter(name: String): String =
    if (name.isEmpty()) "" else name.substring(0, name.offsetByCodePoints(0, 1)).uppercase()
