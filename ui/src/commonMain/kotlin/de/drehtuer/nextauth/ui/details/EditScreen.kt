package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.entries.FolderField
import de.drehtuer.nextauth.ui.entries.failureNotice
import de.drehtuer.nextauth.ui.entries.text

@Composable
internal fun EditScreen(model: EntryDetailsModel, editing: EntryEditing, onBack: () -> Unit) = ScreenFrame(
    "Edit",
    onBack,
    isClosed = true,
    bottom = { MainButton("Save", isBusy = model.isBusy, onClick = model::save) },
) {
    model.failure?.let { ProblemBanner(it.failureNotice, "Try again", model::save) }
    InputField("Provider", editing.provider, problem = editing.nameProblem.current?.text)
    InputField("Account", editing.account)
    InputField("Link to the website (optional)", editing.link, KeyboardType.Uri, editing.linkProblem.current?.text)
    InputField("Note", editing.note, isSingleLine = false)
    FolderField(editing.folders, editing.folder) { editing.folder = it }
    Text(
        "The key cannot be changed. If the website gave you a new one, add it as a new entry.",
        Modifier.padding(horizontal = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
