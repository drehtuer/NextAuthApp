package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_backspace
import de.drehtuer.nextauth.ui.icons.ic_check
import org.jetbrains.compose.resources.DrawableResource

private val GAP = 10.dp

/**
 * Asks for the PIN with keys of its own. A connected keyboard works as well.
 *
 * @param problem why the last PIN was not accepted. It is gone when the user enters the next one.
 */
@Composable
internal fun PinPad(input: PinInput, problem: String?, onConfirm: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(input) { focus.requestFocus() }
    val confirm = { if (input.isLongEnough) onConfirm() }
    Column(
        Modifier.focusRequester(focus).onKeyEvent { input.handle(it, confirm) }.focusable(),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        val shown = problem?.takeIf { input.length == 0 }
        Text(
            shown ?: "Enter your PIN",
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.run { if (shown == null) onSurface else error },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        )
        Dots(input.length)
        Keys(input, confirm)
    }
}

private fun PinInput.handle(event: KeyEvent, onConfirm: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val typed = event.utf16CodePoint.toChar()
    when {
        typed in '0'..'9' -> add(typed)
        event.key == Key.Backspace -> delete()
        event.key == Key.Enter || event.key == Key.NumPadEnter -> onConfirm()
        else -> return false
    }
    return true
}

/** One dot for each digit, and empty ones for those that a PIN has at least. */
@Composable
private fun Dots(length: Int) = FlowRow(
    Modifier.padding(vertical = 8.dp).clearAndSetSemantics {
        contentDescription = if (length == 1) "1 digit entered" else "$length digits entered"
    },
    Arrangement.spacedBy(14.dp),
    Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    repeat(maxOf(length, MIN_PIN_LENGTH)) { index ->
        val look = if (index < length) {
            Modifier.background(colors.primary, CircleShape)
        } else {
            Modifier.border(2.dp, colors.outline, CircleShape)
        }
        Box(Modifier.size(14.dp).then(look))
    }
}

@Composable
private fun Keys(input: PinInput, onConfirm: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
    val colors = MaterialTheme.colorScheme
    for (digits in listOf("123", "456", "789")) {
        KeyRow { for (digit in digits) DigitKey(digit, input) }
    }
    KeyRow {
        IconKey(Res.drawable.ic_backspace, "Delete the last digit", Color.Transparent, colors.onSurfaceVariant) {
            input.delete()
        }
        DigitKey('0', input)
        if (input.isLongEnough) {
            IconKey(Res.drawable.ic_check, UNLOCK, colors.primary, colors.onPrimary, onClick = onConfirm)
        } else {
            IconKey(
                Res.drawable.ic_check,
                UNLOCK,
                colors.surfaceContainerHigh,
                colors.onSurfaceVariant,
                isEnabled = false,
            ) {}
        }
    }
}

private const val UNLOCK = "Unlock"

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP), content = content)

@Composable
private fun RowScope.DigitKey(digit: Char, input: PinInput) =
    Key(MaterialTheme.colorScheme.surfaceContainer, Modifier, onClick = { input.add(digit) }) {
        Text("$digit", style = MaterialTheme.typography.headlineMedium)
    }

@Composable
private fun RowScope.IconKey(
    icon: DrawableResource,
    label: String,
    background: Color,
    foreground: Color,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = Key(background, Modifier.semantics { contentDescription = label }, isEnabled, onClick) {
    SilentIcon(icon, tint = foreground)
}

@Composable
private fun RowScope.Key(
    background: Color,
    modifier: Modifier,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) = Surface(onClick, modifier.weight(1f), isEnabled, CircleShape, background) {
    Box(Modifier.heightIn(min = 72.dp), Alignment.Center) { content() }
}
