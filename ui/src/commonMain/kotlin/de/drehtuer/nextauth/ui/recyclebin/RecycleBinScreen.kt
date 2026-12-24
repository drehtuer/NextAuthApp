package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.hasRecycled
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.ui.common.ProblemText
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.entries.failureText
import de.drehtuer.nextauth.ui.entries.name

private const val LOCKED_OUT =
    "This cannot be undone. Without the key, you may no longer be able to log in to the account."

@Composable
internal fun RecycleBinScreen(model: RecycleBinModel, onBack: () -> Unit) {
    val vault by model.vault.collectAsState()
    ScreenFrame("Recycle bin", onBack) {
        val entries = vault?.recycledEntries().orEmpty()
        if (entries.isEmpty()) Text("There are no deleted entries.")
        model.failure?.let { ProblemText(it.failureText) }
        for (entry in entries) DeletedEntry(model, entry)
        if (vault?.hasRecycled == true) {
            OutlinedButton({ model.ask(PermanentDeletion.All) }, Modifier.fillMaxWidth()) {
                Text("Empty the recycle bin")
            }
        }
    }
    when (val deletion = model.question) {
        null -> Unit
        is PermanentDeletion.One -> Question(
            "Delete ${deletion.entry.content.name} permanently?",
            LOCKED_OUT,
            "Delete permanently",
            model::delete,
            model::cancel,
        )
        PermanentDeletion.All ->
            Question("Delete everything here permanently?", LOCKED_OUT, "Empty", model::delete, model::cancel)
    }
}

@Composable
private fun DeletedEntry(model: RecycleBinModel, entry: VaultEntry) {
    val name = entry.content.name
    Column {
        Text(name, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ model.restore(entry) }, Modifier.semantics { contentDescription = "Restore $name" }) {
                Text("Restore")
            }
            TextButton(
                { model.ask(PermanentDeletion.One(entry)) },
                Modifier.semantics { contentDescription = "Delete $name permanently" },
            ) { Text("Delete permanently") }
        }
        HorizontalDivider()
    }
}
