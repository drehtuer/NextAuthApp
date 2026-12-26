package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_error
import de.drehtuer.nextauth.ui.icons.ic_hidden
import de.drehtuer.nextauth.ui.icons.ic_visible
import kotlinx.coroutines.flow.collectLatest

/**
 * A field for text that is no secret. Below it is the [problem] of its content, or else the [hint]. The Enter
 * key calls [onEnter] if there is one.
 */
@Composable
internal fun InputField(
    label: String,
    state: TextFieldState,
    keyboardType: KeyboardType = KeyboardType.Text,
    problem: String? = null,
    hint: String? = null,
    isSingleLine: Boolean = true,
    modifier: Modifier = Modifier,
    onEnter: (() -> Unit)? = null,
) {
    LocalFieldWindow.current()
    val interactions = remember { MutableInteractionSource() }
    val lines = if (isSingleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine()
    BasicTextField(
        state,
        modifier.asHighAsAllFields(),
        textStyle = inputStyle(),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = keyboardType,
            imeAction = when {
                onEnter != null -> ImeAction.Go
                isSingleLine -> ImeAction.Next
                else -> ImeAction.Default
            },
        ),
        onKeyboardAction = onEnter?.let { { _ -> it() } },
        lineLimits = lines,
        interactionSource = interactions,
        cursorBrush = cursor(problem),
        decorator = decorator(state, interactions, label, problem, hint, lines),
    )
}

/**
 * A field for a passphrase or PIN. It takes pasted text and the input of a connected keyboard. The Enter key calls
 * [onEnter], or goes to the next field if this is null. A [passphrase][isPassphrase] can be made visible.
 */
@Composable
internal fun SecretField(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    problem: String? = null,
    hint: String? = null,
    isPassphrase: Boolean = true,
    onEnter: (() -> Unit)? = null,
) {
    LocalFieldWindow.current()
    var isVisible by remember { mutableStateOf(false) }
    val isInFront = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(isInFront) { if (!isInFront) isVisible = false }
    val focus = LocalFocusManager.current
    val interactions = remember { MutableInteractionSource() }
    val eye: @Composable () -> Unit = {
        if (isVisible) {
            IconAction(Res.drawable.ic_hidden, "Hide the passphrase") { isVisible = false }
        } else {
            IconAction(Res.drawable.ic_visible, "Show the passphrase") { isVisible = true }
        }
    }
    BasicSecureTextField(
        state,
        modifier.asHighAsAllFields().then(if (isVisible) Modifier else Modifier.hiddenFromOtherApps(state)),
        textStyle = inputStyle(),
        textObfuscationMode = if (isVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassphrase) KeyboardType.Password else KeyboardType.NumberPassword,
            imeAction = if (onEnter == null) ImeAction.Next else ImeAction.Done,
        ),
        // Not the next one, which is the eye.
        onKeyboardAction = { if (onEnter == null) focus.moveFocus(FocusDirection.Down) else onEnter() },
        interactionSource = interactions,
        cursorBrush = cursor(problem),
        decorator = decorator(
            state,
            interactions,
            label,
            problem,
            hint,
            TextFieldLineLimits.SingleLine,
            eye.takeIf { isPassphrase },
        ),
    )
}

/** Says what is wrong with an input. A screen reader reads it when it appears. */
@Composable
internal fun ProblemText(text: String, modifier: Modifier = Modifier) = Row(
    modifier.semantics { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = MaterialTheme.colorScheme.error
    SilentIcon(Res.drawable.ic_error, Modifier.size(16.dp), color)
    Text(text, color = color, style = smallStyle())
}

/**
 * Scrolls to it while its field [has the focus][isFocused], when it appears and when the keyboard changes its height.
 * By itself, only the line of the input stays in view.
 */
@Composable
private fun Modifier.keptInView(isFocused: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(isFocused, keyboard, density) {
        if (isFocused) {
            snapshotFlow { keyboard.getBottom(density) }.collectLatest {
                // The screen gets its new height in this frame.
                withFrameNanos {}
                requester.bringIntoView()
            }
        }
    }
    return bringIntoViewRequester(requester)
}

private fun Modifier.asHighAsAllFields() = fillMaxWidth().defaultMinSize(minHeight = 56.dp)

@Composable
private fun inputStyle() = MaterialTheme.run { typography.bodyLarge.copy(color = colorScheme.onSurface) }

@Composable
private fun smallStyle() = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)

@Composable
private fun cursor(problem: String?) =
    SolidColor(MaterialTheme.colorScheme.run { if (problem == null) primary else error })

/** Draws a field with an edge, and with its label inside of it at the top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun decorator(
    state: TextFieldState,
    interactions: InteractionSource,
    label: String,
    problem: String?,
    hint: String?,
    lines: TextFieldLineLimits,
    trailing: (@Composable () -> Unit)? = null,
): TextFieldDecorator {
    val colors = OutlinedTextFieldDefaults.colors(errorTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant)
    val isFocused by interactions.collectIsFocusedAsState()
    val below: (@Composable () -> Unit)? = when {
        problem != null -> {
            { ProblemText(problem, Modifier.keptInView(isFocused)) }
        }
        hint != null -> {
            { Text(hint, style = smallStyle()) }
        }
        else -> null
    }
    return TextFieldDefaults.decorator(
        state,
        enabled = true,
        lineLimits = lines,
        outputTransformation = null,
        interactionSource = interactions,
        labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
        label = { Text(label, style = smallStyle()) },
        trailingIcon = trailing,
        supportingText = below,
        isError = problem != null,
        colors = colors,
        container = {
            OutlinedTextFieldDefaults.Container(
                enabled = true,
                // With a problem, the edge is as strong as in the focused field.
                isError = problem != null,
                interactionSource = interactions,
                colors = colors,
                shape = MaterialTheme.shapes.small,
                unfocusedBorderThickness = if (problem == null) 1.dp else 2.dp,
            )
        },
    )
}

/**
 * The field draws dots, but gives the typed text to the accessibility interface of Android, where other apps can read
 * it. They get as many dots instead.
 */
private fun Modifier.hiddenFromOtherApps(state: TextFieldState) = semantics {
    val dots = AnnotatedString("•".repeat(state.text.length))
    editableText = dots
    inputText = dots
}
