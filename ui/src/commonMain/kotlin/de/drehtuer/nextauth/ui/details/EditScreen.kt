package de.drehtuer.nextauth.ui.details

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.entries.FolderChoices
import de.drehtuer.nextauth.ui.entries.failureText
import de.drehtuer.nextauth.ui.entries.text

@Composable
internal fun EditScreen(model: EntryDetailsModel, editing: EntryEditing, onBack: () -> Unit) {
    fun text(problem: EntryProblem) = problem.text.takeIf { problem in editing.problems }
    ScreenFrame("Edit the entry", onBack) {
        InputField("Provider", editing.provider, problem = text(EntryProblem.NO_NAME))
        InputField("Account", editing.account)
        InputField("Link (optional)", editing.link, KeyboardType.Uri, text(EntryProblem.INVALID_LINK))
        InputField("Note (optional)", editing.note, isSingleLine = false)
        FolderChoices(editing.folders, editing.folder) { editing.folder = it }
        Text("The key and the settings of the code stay as they are.")
        model.failure?.let { ProblemText(it.failureText) }
        MainButton("Save", model.isBusy, "Saving the changes", model::save)
    }
}
