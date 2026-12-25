package de.drehtuer.nextauth.ui.entries

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.countEntriesBelow
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Question

/** Asks for the name of a folder, or before one is deleted. */
@Composable
internal fun FolderDialogs(model: FoldersModel, vault: Vault) {
    model.naming?.let { NameDialog(model, it) }
    model.deleting?.let { folder ->
        Question(
            "Delete the folder “${folder.name}”?",
            "Delete the folder",
            model::delete,
            { model.deleting = null },
            cancel = "Keep it",
        ) { Text(warning(vault.countEntriesBelow(folder.id))) }
    }
}

@Composable
private fun NameDialog(model: FoldersModel, naming: FolderNaming) = Question(
    if (naming.folder == null) NEW_FOLDER else "Rename the folder",
    "Cancel",
    model::cancelNaming,
    confirm = {
        MainButton(if (naming.folder == null) "Create" else "Rename", Modifier, onClick = model::saveName)
    },
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    InputField("Name", naming.name, problem = naming.problem.current, modifier = Modifier.focusRequester(focus))
}

internal const val NEW_FOLDER = "New folder"

/** What deleting a folder with [count] entries means. */
private fun warning(count: Int): String {
    if (count == 0) return "It goes to the recycle bin, and you can restore it from there."
    val entries = if (count == 1) "1 entry goes" else "$count entries go"
    val them = if (count == 1) "it" else "them"
    return "Its $entries to the recycle bin with it. You can restore $them from there. " +
        "Two-factor login stays on at the providers."
}
