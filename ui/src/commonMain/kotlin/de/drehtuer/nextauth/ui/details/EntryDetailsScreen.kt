package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.domain.vault.isWebAddress
import de.drehtuer.nextauth.ui.common.DetailRow
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.QuietBanner
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.common.dateText
import de.drehtuer.nextauth.ui.entries.FailureBanner
import de.drehtuer.nextauth.ui.entries.title
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_chevron_right
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_edit
import de.drehtuer.nextauth.ui.icons.ic_info
import de.drehtuer.nextauth.ui.icons.ic_key
import de.drehtuer.nextauth.ui.icons.ic_open_link
import de.drehtuer.nextauth.ui.icons.ic_star
import de.drehtuer.nextauth.ui.icons.ic_star_filled
import de.drehtuer.nextauth.ui.lock.UnlockAgainDialog

@Composable
internal fun EntryDetailsScreen(
    model: EntryDetailsModel,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val vault by model.vault.collectAsState()
    val entry = vault?.entries?.find { it.id == model.id }
    val editing = model.editing
    val parameters = entry?.content?.parameters
    when {
        // Another device can have deleted it.
        entry == null -> Gone(onBack)
        editing != null -> EditScreen(model, editing, onBack)
        model.isKeyVisible && parameters != null ->
            KeyScreen(entry.content, parameters, model.qrCodes, onCopy, onBack)
        else -> {
            val folder = vault?.folderChoices()?.find { it.id == entry.folder }?.path?.joinToString(" / ")
            Details(model, entry, folder, onBack, onOpenLink)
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
    if (model.isDeleting && entry != null) DeleteQuestion(model, entry.content.title)
    if (model.isDiscarding) {
        Question(
            "Discard your changes?",
            "The entry stays as it was.",
            "Discard",
            model::discard,
            model::keep,
            cancel = "Keep editing",
        )
    }
}

@Composable
private fun Gone(onBack: () -> Unit) = ScreenFrame("Entry", onBack) {
    LargeCard(Res.drawable.ic_info, Notice("This entry is gone", "It was deleted in the meantime.")) {
        MainButton("Back", Modifier, onClick = onBack)
    }
}

@Composable
private fun Details(
    model: EntryDetailsModel,
    entry: VaultEntry,
    folder: String?,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
) = ScreenFrame(
    entry.content.title,
    onBack,
    actions = {
        IconAction(Res.drawable.ic_edit, "Edit", onClick = model::edit)
        IconAction(Res.drawable.ic_delete, "Delete") { model.isDeleting = true }
    },
) {
    FailureBanner(model.change)
    RowGroup { FavouriteRow(entry.content.favourite, model::setFavourite) }
    RowGroup {
        DetailRow("Account", entry.content.account)
        Website(entry.content.link, onOpenLink)
        DetailRow("Note", entry.content.note)
        DetailRow("Folder", folder.orEmpty())
        DetailRow("Added", dateText(entry.created))
    }
    if (entry.content.parameters == null) {
        QuietBanner(
            Notice(
                "This entry has no code that NextAuth supports",
                "It comes from another KeePass app and stays unchanged in your vault.",
            ),
        )
    } else {
        RowGroup {
            InfoRow(
                Res.drawable.ic_key,
                "Show the key and QR code",
                "To add this entry to another device",
                Modifier.clickable(role = Role.Button, onClick = model::askForKey),
            ) { SilentIcon(Res.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** The whole row is the switch. */
@Composable
private fun FavouriteRow(isFavourite: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier
        .toggleable(isFavourite, role = Role.Switch, onValueChange = onChange)
        // The switch changes when the vault is saved, and TalkBack only speaks of that if there are words for it.
        .semantics { stateDescription = if (isFavourite) "On" else "Off" }
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .padding(16.dp, 8.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    val colors = MaterialTheme.colorScheme
    SilentIcon(
        if (isFavourite) Res.drawable.ic_star_filled else Res.drawable.ic_star,
        tint = if (isFavourite) colors.secondary else colors.onSurfaceVariant,
    )
    Text("Favourite", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Switch(isFavourite, onCheckedChange = null)
}

/** Another app can have stored something else as the link, which is only shown. */
@Composable
private fun Website(link: String, onOpenLink: (String) -> Unit) = if (isWebAddress(link)) {
    val color = MaterialTheme.colorScheme.primary
    DetailRow("Website", link, color = color) {
        IconAction(Res.drawable.ic_open_link, "Open the website", tint = color) { onOpenLink(link) }
    }
} else {
    DetailRow("Website", link)
}

@Composable
private fun DeleteQuestion(model: EntryDetailsModel, title: String) =
    Question("Delete $title?", "Delete", model::delete, { model.isDeleting = false }, cancel = "Keep it") {
        Text("It goes to the recycle bin, and you can restore it from there.")
        WarningBanner(
            Notice(
                "Two-factor login stays on",
                "$title will still ask for a code. Turn it off there first, or you may no longer be able to log in.",
            ),
        )
    }
