package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

/** A field for text that is no secret, with the [problem] of its content below. */
@Composable
internal fun InputField(
    label: String,
    state: TextFieldState,
    keyboardType: KeyboardType = KeyboardType.Text,
    problem: String? = null,
    isSingleLine: Boolean = true,
) {
    OutlinedTextField(
        state,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = problem?.let { { ProblemText(it) } },
        isError = problem != null,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = keyboardType,
            imeAction = if (isSingleLine) ImeAction.Next else ImeAction.Default,
        ),
        lineLimits = if (isSingleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(),
    )
}
