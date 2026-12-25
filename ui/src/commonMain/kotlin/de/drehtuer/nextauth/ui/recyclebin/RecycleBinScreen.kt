package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.hasRecycled
import de.drehtuer.nextauth.domain.vault.recycledAt
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.LetterCircle
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.recentDateText
import de.drehtuer.nextauth.ui.entries.failureNotice
import de.drehtuer.nextauth.ui.entries.name
import de.drehtuer.nextauth.ui.entries.title
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_restore

@Composable
internal fun RecycleBinScreen(model: RecycleBinModel, onBack: () -> Unit) {
    val vault = model.vault.collectAsState().value ?: return
    val entries = vault.recycledEntries()
    ScreenFrame("Recycle bin", onBack, actions = { if (vault.hasRecycled) EmptyButton(model) }) {
        model.failure?.let { ProblemBanner(it.failureNotice, "Try again", model::tryAgain) }
        if (entries.isEmpty()) {
            LargeCard(
                Res.drawable.ic_delete,
                Notice("The recycle bin is empty", "Entries you delete come here first."),
            )
        } else {
            Text(
                "Deleted entries stay here until you delete them permanently.",
                Modifier.padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            RowGroup {
                entries.forEachIndexed { index, entry ->
                    // Begins below the text.
                    if (index > 0) HorizontalDivider(Modifier.padding(start = 72.dp))
                    DeletedEntry(model, vault, entry)
                }
            }
        }
    }
    model.question?.let { PermanentQuestion(model, it, entries.size) }
}

@Composable
private fun EmptyButton(model: RecycleBinModel) = TextButton(
    { model.ask(PermanentDeletion.All) },
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
) { Text("Empty") }

@Composable
private fun PermanentQuestion(model: RecycleBinModel, deletion: PermanentDeletion, count: Int) = when (deletion) {
    is PermanentDeletion.One -> Question(
        "Delete ${deletion.entry.content.title} permanently?",
        "Delete permanently",
        model::delete,
        model::cancel,
        cancel = "Keep it",
        icon = Res.drawable.ic_delete,
    ) {
        Text("This cannot be undone. If the website still asks for a code, you are locked out of the account.")
    }
    PermanentDeletion.All -> Question(
        "Empty the recycle bin?",
        "Delete permanently",
        model::delete,
        model::cancel,
        cancel = "Keep them",
        icon = Res.drawable.ic_delete,
    ) {
        Text(
            "${countText(count)} deleted permanently. This cannot be undone. If a website still asks for a code, " +
                "you are locked out of the account.",
        )
    }
}

/** Only folders can be left, which another app has deleted. */
internal fun countText(count: Int): String = when (count) {
    0 -> "Empty folders are"
    1 -> "1 entry is"
    else -> "$count entries are"
}

@Composable
private fun DeletedEntry(model: RecycleBinModel, vault: Vault, entry: VaultEntry) = Row(
    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 16.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val content = entry.content
    LetterCircle(content.title)
    Column(Modifier.weight(1f).padding(16.dp, 8.dp).semantics(mergeDescendants = true) {}) {
        val deleted = vault.recycledAt(entry)?.let { "deleted ${recentDateText(it, model.now())}" }
        val account = content.account.takeIf { content.provider.isNotEmpty() && it.isNotEmpty() }
        Text(content.title, style = MaterialTheme.typography.bodyLarge)
        Text(
            listOfNotNull(account, deleted).joinToString(", "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    IconAction(Res.drawable.ic_restore, "Restore ${content.name}", tint = MaterialTheme.colorScheme.primary) {
        model.restore(entry)
    }
    IconAction(Res.drawable.ic_delete, "Delete ${content.name} permanently") {
        model.ask(PermanentDeletion.One(entry))
    }
}
