package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import de.drehtuer.nextauth.domain.otp.groupedForReading
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LetterCircle
import de.drehtuer.nextauth.ui.common.OneLine
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.isFontLarge
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_check
import de.drehtuer.nextauth.ui.icons.ic_copy
import de.drehtuer.nextauth.ui.icons.ic_more
import de.drehtuer.nextauth.ui.icons.ic_star_filled
import de.drehtuer.nextauth.ui.theme.CodeStyle
import kotlin.math.ceil

/** High enough for a code, so that the list does not move when one appears. */
private val MIN_ROW_HEIGHT = 72.dp

/** Enough for the two names, which with a large font are higher than the code that takes their place. */
@Composable
private fun rowHeight(): Dp = with(LocalDensity.current) {
    // Android enlarges small sizes more than large ones. A line grows like its font, up to a whole pixel.
    val names = MaterialTheme.typography.run { listOf(bodyLarge, bodyMedium) }
        .sumOf { ceil(it.fontSize.toPx() * (it.lineHeight.value / it.fontSize.value)).toInt() }
    max(MIN_ROW_HEIGHT, names.toDp() + 16.dp)
}

/**
 * An entry of the list, with its [code] if this is revealed. An entry that has none leads to its details. The [folder]
 * is the name of the one that the entry is in, if it is not clear from where the row is.
 * With a long press, [onSelect] begins to select entries.
 */
@Composable
internal fun EntryRow(
    content: EntryContent,
    code: CurrentCode?,
    isCopied: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onDetails: () -> Unit,
    folder: String? = null,
    onSelect: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when {
        code == null -> Color.Transparent to colors.onSurface
        code.validity.expiresSoon -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.primaryContainer to colors.onPrimaryContainer
    }
    Row(
        Modifier.fillMaxWidth().background(background).heightIn(min = rowHeight()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = rowHeight())
                .combinedClickable(
                    onLongClickLabel = "Select",
                    onLongClick = onSelect,
                    onClick = if (content.parameters == null) onDetails else onToggle,
                )
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
                .spoken(spokenText(content, code, folder), code),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            if (code == null) {
                LetterCircle(content.title)
                Names(content, folder)
            } else {
                Countdown(code.validity, foreground)
                Code(content, code, foreground)
            }
        }
        if (code == null) {
            IconAction(
                Res.drawable.ic_more,
                "Details of ${content.name}",
                Modifier.padding(horizontal = 4.dp),
                colors.onSurfaceVariant,
                onClick = onDetails,
            )
        } else {
            CopyButton(isCopied, foreground, background, onCopy)
        }
    }
}

/** An entry that can be selected. */
@Composable
internal fun SelectableRow(content: EntryContent, isSelected: Boolean, folder: String?, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.primaryContainer else Color.Transparent)
            .heightIn(min = rowHeight())
            .selectable(isSelected, role = Role.Checkbox, onClick = onToggle)
            .padding(16.dp, 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Select ${spokenName(content, folder)}" },
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        val circle = Modifier.size(40.dp).clip(CircleShape)
        if (isSelected) {
            Box(circle.background(colors.primary), Alignment.Center) {
                SilentIcon(Res.drawable.ic_check, tint = colors.onPrimary)
            }
        } else {
            Box(circle.border(2.dp, colors.onSurfaceVariant, CircleShape))
        }
        Names(content, folder, Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun Names(content: EntryContent, folder: String?, modifier: Modifier = Modifier) = Column(modifier) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OneLine(
            content.title,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (content.favourite) {
            SilentIcon(Res.drawable.ic_star_filled, Modifier.size(16.dp), MaterialTheme.colorScheme.secondary)
        }
    }
    val second = when {
        content.parameters == null -> "No code in this entry"
        content.provider.isEmpty() -> inFolder("", folder)
        else -> inFolder(content.account, folder)
    }
    if (second.isNotEmpty()) OneLine(second, color = quiet, style = MaterialTheme.typography.bodyMedium)
}

/**
 * When the code is about to change, this is said in words, so that it is visible without colours. A name that is too
 * long for the line does not push the seconds out of it. With a large font, there is hardly room for more than them.
 */
@Composable
private fun Code(content: EntryContent, code: CurrentCode, color: Color) = Column {
    val seconds = code.validity.seconds
    val style = MaterialTheme.typography.labelMedium
    when {
        !code.validity.expiresSoon -> OneLine(content.name, color = color, style = style)
        isFontLarge() -> OneLine("New code in $seconds s, ${content.title}", color = color, style = style)
        else -> OneLine(
            "${content.title}, new code in $seconds s",
            color = color,
            style = style,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
    OneLine(groupedForReading(code.digits), color = color, style = CodeStyle)
}

@Composable
private fun CopyButton(isCopied: Boolean, background: Color, foreground: Color, onCopy: () -> Unit) {
    val text = if (isCopied) "Copied" else "Copy"
    Button(
        onCopy,
        Modifier.padding(start = 8.dp, end = 12.dp).heightIn(min = 48.dp).semantics {
            contentDescription = if (isCopied) text else "Copy the code"
            if (isCopied) liveRegion = LiveRegionMode.Polite
        },
        colors = ButtonDefaults.buttonColors(background, foreground),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        SilentIcon(if (isCopied) Res.drawable.ic_check else Res.drawable.ic_copy, Modifier.size(20.dp))
        if (!isFontLarge()) Text(text, Modifier.padding(start = 8.dp).clearAndSetSemantics {})
    }
}

/**
 * Has a screen reader say only the [text]. TalkBack repeats a description with the focus when it changes, and one with
 * the seconds of the [code] always does. It does not repeat a text, so this is announced once, when the code appears.
 */
@Composable
private fun Modifier.spoken(text: String, code: CurrentCode?): Modifier {
    val now = code?.run { digits to validity.seconds }
    val atFirst = remember(code == null) { now }
    return clearAndSetSemantics {
        if (now == null) {
            contentDescription = text
        } else {
            this.text = AnnotatedString(text)
            if (now == atFirst) liveRegion = LiveRegionMode.Polite
        }
    }
}

/** The [text] and the name of the [folder], if there is one. */
private fun inFolder(text: String, folder: String?): String = if (folder == null) text else "$text in $folder".trim()

private fun spokenName(content: EntryContent, folder: String?): String {
    val name = inFolder(content.name, folder)
    return if (content.favourite) "$name, favourite" else name
}

/** What a screen reader says for the entry, and what a tap on it does. It spells the digits of the code. */
internal fun spokenText(content: EntryContent, code: CurrentCode?, folder: String? = null): String {
    val name = spokenName(content, folder)
    return when {
        content.parameters == null -> "Open the details of $name"
        code == null -> "Show the code of $name"
        else -> {
            val digits = code.digits.toList().joinToString(" ")
            val seconds = code.validity.seconds.let { if (it == 1) "1 second" else "$it seconds" }
            "$name, $digits, $seconds left. Hide the code"
        }
    }
}
