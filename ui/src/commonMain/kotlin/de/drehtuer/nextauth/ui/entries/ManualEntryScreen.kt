package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.FolderChoice
import de.drehtuer.nextauth.ui.common.Choices
import de.drehtuer.nextauth.ui.common.DropdownField
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SectionTitle
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_expand
import java.util.UUID

@Composable
internal fun ManualEntryScreen(model: ManualEntryModel, onBack: () -> Unit) {
    ScreenFrame(
        "Type the key",
        onBack,
        gap = 12.dp,
        bottom = { MainButton("Add the entry", isBusy = model.isBusy, onClick = model::add) },
    ) {
        model.adding.failure?.let { ProblemBanner(it.failureNotice, "Try again", model.adding::save) }
        InputField("Provider", model.provider, problem = model.nameProblem.current?.text)
        InputField("Account", model.account)
        InputField(
            "Key",
            model.key,
            // This kind of keyboard does not learn what is typed.
            KeyboardType.Password,
            model.keyProblem.current?.let { if (model.key.text.isBlank()) "Enter the key" else it.text },
            "Spaces and lower case are fine",
        )
        InputField("Link to the website (optional)", model.link, KeyboardType.Uri, model.linkProblem.current?.text)
        FolderField(model.folders, model.folder) { model.folder = it }
        if (model.isAdvanced) {
            AdvancedSettings(model)
        } else {
            PlainButton("Advanced settings", icon = Res.drawable.ic_expand) { model.isAdvanced = true }
        }
    }
    DuplicateQuestion(model.adding)
    if (model.isDiscarding) {
        Question(
            "Discard this entry?",
            "What you typed is lost.",
            "Discard",
            model::discard,
            model::keep,
            cancel = "Keep editing",
        )
    }
}

@Composable
private fun AdvancedSettings(model: ManualEntryModel) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle("Advanced settings")
    Text(
        "Change these only if the website tells you to.",
        Modifier.padding(horizontal = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    Choices("Algorithm", OtpAlgorithm.entries, model.algorithm, { it.text }) { model.algorithm = it }
    Choices("Digits", OtpParameters.SUPPORTED_DIGITS.toList(), model.digits, { "$it digits" }) { model.digits = it }
    InputField("Seconds per code", model.period, KeyboardType.Number, model.periodProblem.current?.text)
}

/** Names the entry that has the same key, if there is one. */
@Composable
internal fun DuplicateQuestion(adding: EntryAdding) {
    val existing = adding.duplicate ?: return
    Question(
        "You already have this one",
        "Cancel",
        adding::cancel,
        confirm = { EdgeButton("Add another one", Modifier, onClick = adding::save) },
    ) { Text("${existing.content.name} uses the same key. Another entry would show the same codes.") }
}

/** The top level or one of the [folders]. Nothing if there are none. */
@Composable
internal fun FolderField(
    folders: List<FolderChoice>,
    selected: UUID?,
    label: String = "Folder",
    onSelect: (UUID?) -> Unit,
) {
    if (folders.isEmpty()) return
    val names = folders.associate { it.id to it.path.joinToString(" / ") }
    DropdownField(label, listOf(null) + names.keys, selected, { names[it] ?: "Top level" }, onSelect)
}
