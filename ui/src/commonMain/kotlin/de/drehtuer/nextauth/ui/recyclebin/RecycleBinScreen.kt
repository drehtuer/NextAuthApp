package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import de.drehtuer.nextauth.domain.vault.RecycledItem
import de.drehtuer.nextauth.domain.vault.hasRecycled
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.domain.vault.recycledItems
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.LetterCircle
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.recentDateText
import de.drehtuer.nextauth.ui.entries.FailureBanner
import de.drehtuer.nextauth.ui.entries.entriesText
import de.drehtuer.nextauth.ui.entries.name
import de.drehtuer.nextauth.ui.entries.title
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_folder
import de.drehtuer.nextauth.ui.icons.ic_restore

@Composable
internal fun RecycleBinScreen(model: RecycleBinModel, onBack: () -> Unit) {
    val vault = model.vault.collectAsState().value ?: return
    val items = vault.recycledItems()
    ScreenFrame("Recycle bin", onBack, actions = { if (vault.hasRecycled) EmptyButton(model) }) {
        FailureBanner(model.change)
        if (items.isEmpty()) {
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
                items.forEachIndexed { index, item ->
                    // Begins below the text.
                    if (index > 0) HorizontalDivider(Modifier.padding(start = 72.dp))
                    DeletedItem(model, item)
                }
            }
        }
    }
    model.question?.let { PermanentQuestion(model, it, vault.recycledEntries().size) }
}

@Composable
private fun EmptyButton(model: RecycleBinModel) = TextButton(
    { model.ask(PermanentDeletion.All) },
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
) { Text("Empty") }

@Composable
private fun PermanentQuestion(model: RecycleBinModel, deletion: PermanentDeletion, count: Int) = when (deletion) {
    is PermanentDeletion.One -> Question(
        "Delete ${deletion.item.title} permanently?",
        "Delete permanently",
        model::delete,
        model::cancel,
        cancel = "Keep it",
        icon = Res.drawable.ic_delete,
    ) {
        Text(warning(deletion.item))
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

private fun warning(item: RecycledItem) = when {
    item is RecycledItem.Entry ->
        "This cannot be undone. If the website still asks for a code, you are locked out of the account."
    item is RecycledItem.Folder && item.entryCount > 0 ->
        "${countText(item.entryCount)} deleted with it. This cannot be undone. If a website still asks for a code, " +
            "you are locked out of the account."
    else -> "This cannot be undone."
}

/** There can also be only folders. */
internal fun countText(count: Int): String = when (count) {
    0 -> "Empty folders are"
    1 -> "1 entry is"
    else -> "$count entries are"
}

private val RecycledItem.title: String
    get() = when (this) {
        is RecycledItem.Entry -> entry.content.title
        is RecycledItem.Folder -> folder.name
    }

/** What a screen reader says for it. */
private val RecycledItem.name: String
    get() = when (this) {
        is RecycledItem.Entry -> entry.content.name
        is RecycledItem.Folder -> folder.name
    }

/** What is known apart from the title, or null. */
private val RecycledItem.description: String?
    get() = when (this) {
        is RecycledItem.Entry -> entry.content.run { account.takeIf { provider.isNotEmpty() && it.isNotEmpty() } }
        is RecycledItem.Folder -> "Folder with ${entriesText(entryCount)}"
    }

@Composable
private fun DeletedItem(model: RecycleBinModel, item: RecycledItem) = Row(
    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 16.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    when (item) {
        is RecycledItem.Entry -> LetterCircle(item.title)
        is RecycledItem.Folder -> Box(Modifier.size(40.dp), Alignment.Center) {
            SilentIcon(Res.drawable.ic_folder, tint = MaterialTheme.colorScheme.primary)
        }
    }
    Column(Modifier.weight(1f).padding(16.dp, 8.dp).semantics(mergeDescendants = true) {}) {
        Text(item.title, style = MaterialTheme.typography.bodyLarge)
        Text(
            listOfNotNull(item.description, "deleted ${recentDateText(item.deleted, model.now())}").joinToString(", "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    IconAction(Res.drawable.ic_restore, "Restore ${item.name}", tint = MaterialTheme.colorScheme.primary) {
        model.restore(item)
    }
    IconAction(
        Res.drawable.ic_delete,
        "Delete ${item.name} permanently",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        model.ask(PermanentDeletion.One(item))
    }
}
