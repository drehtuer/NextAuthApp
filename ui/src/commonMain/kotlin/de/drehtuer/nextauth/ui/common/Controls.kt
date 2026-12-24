package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * A field for a passphrase or PIN. It takes pasted text and the input of a connected keyboard. The Enter key calls
 * [onEnter], or goes to the next field if this is null.
 */
@Composable
internal fun SecretField(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    isVisible: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Password,
    onEnter: (() -> Unit)? = null,
) {
    OutlinedSecureTextField(
        state = state,
        modifier = modifier.fillMaxWidth().then(if (isVisible) Modifier else Modifier.hiddenFromOtherApps(state)),
        label = { Text(label) },
        textObfuscationMode = if (isVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (onEnter == null) ImeAction.Next else ImeAction.Done,
        ),
        onKeyboardAction = onEnter?.let { KeyboardActionHandler { _ -> it() } },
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

/** A checkbox that can be switched on its whole line. */
@Composable
internal fun CheckboxLine(text: String, isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(isChecked, role = Role.Checkbox, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(isChecked, onCheckedChange = null)
        Text(text)
    }
}

/** Says what went wrong. A screen reader reads it when it appears. */
@Composable
internal fun ProblemText(text: String) {
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
    )
}

/** The main button of a screen, or [busyText] while its action is running. */
@Composable
internal fun MainButton(text: String, isBusy: Boolean, busyText: String, onClick: () -> Unit) {
    if (isBusy) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator()
            Text(busyText, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    } else {
        Button(onClick, Modifier.fillMaxWidth()) { Text(text) }
    }
}
