package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.ui.common.Choices
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame

@Composable
internal fun ManualEntryScreen(model: ManualEntryModel, onBack: () -> Unit) {
    var isAdvanced by remember { mutableStateOf(false) }
    ScreenFrame("Add an entry", onBack) {
        Text("The provider shows the key next to its QR code, often as a way for those who cannot scan it.")
        InputField("Provider", model.provider, problem = model.problemText(EntryProblem.NO_NAME))
        InputField("Account", model.account)
        // This kind of keyboard does not learn what is typed.
        InputField("Key", model.key, KeyboardType.Password, model.problemText(EntryProblem.INVALID_KEY))
        InputField("Link (optional)", model.link, KeyboardType.Uri, model.problemText(EntryProblem.INVALID_LINK))
        if (model.folders.isNotEmpty()) {
            val names = model.folders.associate { it.id to it.path.joinToString(" / ") }
            Choices("Folder", listOf(null) + names.keys, model.folder, { names[it] ?: "None" }) { model.folder = it }
        }
        // A problem there must not stay hidden.
        if (isAdvanced || EntryProblem.INVALID_PERIOD in model.problems) {
            AdvancedSettings(model)
        } else {
            TextButton({ isAdvanced = true }) { Text("Advanced settings") }
        }
        model.adding.failure?.let { ProblemText(it.failureText) }
        MainButton("Add", model.isBusy, "Saving the entry", model::add)
    }
    DuplicateQuestion(model.adding)
    if (model.isDiscarding) {
        Question(
            "Discard the entry?",
            "What you have typed is not saved.",
            "Discard",
            model::discard,
            model::keep,
        )
    }
}

private fun ManualEntryModel.problemText(problem: EntryProblem) = problem.text.takeIf { problem in problems }

@Composable
private fun AdvancedSettings(model: ManualEntryModel) {
    Text("Change these only if the provider names other values.")
    Choices("Algorithm", OtpAlgorithm.entries, model.algorithm, { it.text }) { model.algorithm = it }
    Choices("Digits", OtpParameters.SUPPORTED_DIGITS.toList(), model.digits, Int::toString) { model.digits = it }
    InputField(
        "Seconds until the code changes",
        model.period,
        KeyboardType.Number,
        model.problemText(EntryProblem.INVALID_PERIOD),
    )
}

@Composable
private fun InputField(
    label: String,
    state: TextFieldState,
    keyboardType: KeyboardType = KeyboardType.Text,
    problem: String? = null,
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
            imeAction = ImeAction.Next,
        ),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

/** Names the entry that has the same key, if there is one. */
@Composable
internal fun DuplicateQuestion(adding: EntryAdding) {
    val existing = adding.duplicate ?: return
    Question(
        "Add it again?",
        "There is already an entry with this key: ${existing.content.name}. It stays as it is.",
        "Add another one",
        adding::save,
        adding::cancel,
    )
}
