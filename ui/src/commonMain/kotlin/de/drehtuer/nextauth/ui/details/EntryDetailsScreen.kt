package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.domain.vault.isWebAddress
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.entries.failureText
import de.drehtuer.nextauth.ui.entries.name
import de.drehtuer.nextauth.ui.lock.UnlockAgainDialog
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.toJavaInstant

@Composable
internal fun EntryDetailsScreen(model: EntryDetailsModel, onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    val vault by model.vault.collectAsState()
    val entry = vault?.entries?.find { it.id == model.id }
    val editing = model.editing
    when {
        // Another device can have deleted it.
        entry == null -> ScreenFrame("Entry", onBack) { Text("This entry no longer exists.") }
        editing != null -> EditScreen(model, editing, onBack)
        else -> ScreenFrame(entry.content.run { provider.ifEmpty { account } }, onBack) {
            val folder = vault?.folderChoices()?.find { it.id == entry.folder }?.path?.joinToString(" / ")
            Texts(entry, folder)
            Actions(model, entry, onOpenLink)
            entry.content.parameters?.takeIf {
                model.isKeyVisible
            }?.let { KeyWithQrCode(entry.content, it, model.qrCodes) }
        }
    }
    model.asking?.let {
        UnlockAgainDialog(
            it,
            "Unlock to see the key",
            "Whoever sees the key can create your codes.",
            model::cancelAsking,
        )
    }
    if (model.isDeleting && entry != null) DeleteQuestion(model, entry)
    if (model.isDiscarding) {
        Question("Discard the changes?", "They are not saved.", "Discard", model::discard, model::keep)
    }
}

@Composable
private fun Texts(entry: VaultEntry, folder: String?) {
    val content = entry.content
    Detail("Provider", content.provider)
    Detail("Account", content.account)
    Detail("Link", content.link)
    Detail("Note", content.note)
    Detail("Folder", folder.orEmpty())
    Detail("Added", dateText(entry))
}

/** Nothing if there is no [text]. */
@Composable
private fun Detail(label: String, text: String) {
    if (text.isEmpty()) return
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(text)
    }
}

@Composable
private fun Actions(model: EntryDetailsModel, entry: VaultEntry, onOpenLink: (String) -> Unit) {
    val link = entry.content.link
    if (isWebAddress(link)) {
        OutlinedButton({ onOpenLink(link) }, Modifier.fillMaxWidth()) { Text("Open the link") }
    }
    Button(model::edit, Modifier.fillMaxWidth()) { Text("Edit") }
    if (entry.content.parameters != null && !model.isKeyVisible) {
        OutlinedButton(model::askForKey, Modifier.fillMaxWidth()) { Text("Show the key") }
    }
    OutlinedButton({ model.isDeleting = true }, Modifier.fillMaxWidth()) { Text("Delete") }
    model.failure?.let { ProblemText(it.failureText) }
}

@Composable
private fun DeleteQuestion(model: EntryDetailsModel, entry: VaultEntry) = Question(
    "Delete ${entry.content.name}?",
    "The entry goes to the recycle bin. This does not turn off two-factor login at the provider: " +
        "without the code, you may no longer be able to log in there.",
    "Delete",
    model::delete,
    onCancel = { model.isDeleting = false },
)

private fun dateText(entry: VaultEntry): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withZone(ZoneId.systemDefault())
        .format(entry.created.toJavaInstant())
