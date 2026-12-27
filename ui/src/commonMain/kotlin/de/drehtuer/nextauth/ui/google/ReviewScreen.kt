package de.drehtuer.nextauth.ui.google

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.google.ExportedEntry
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SectionTitle
import de.drehtuer.nextauth.ui.common.Tick
import de.drehtuer.nextauth.ui.entries.FailureBanner
import de.drehtuer.nextauth.ui.entries.FolderField
import de.drehtuer.nextauth.ui.entries.entriesText
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_error

/** Lets the user choose what is imported, and where to. */
@Composable
internal fun ReviewScreen(model: ImportModel, review: ImportReview, onBack: () -> Unit) = ScreenFrame(
    IMPORT,
    onBack,
    bottom = {
        if (review.usable.isEmpty()) {
            MainButton("Done", onClick = model::finish)
        } else {
            val count = review.chosen.size
            MainButton(
                "Import ${entriesText(count)}",
                isEnabled = count > 0,
                isBusy = model.isBusy,
                onClick = model::import,
            )
        }
    },
) {
    FailureBanner(model.change)
    if (review.usable.isNotEmpty() || review.unusable.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("${entriesText(review.usable.size)} found")
            RowGroup {
                review.usable.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp))
                    ItemRow(item)
                }
            }
        }
    }
    if (review.unusable.isNotEmpty()) Unusable(review.unusable)
    if (review.usable.isNotEmpty()) FolderField(review.folders, review.folder, "Put them into") { review.folder = it }
}

@Composable
private fun ItemRow(item: ImportItem) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(item.isSelected, role = Role.Checkbox) { item.isSelected = it }
        .heightIn(min = 72.dp)
        .padding(16.dp, 8.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    val account = item.account
    Tick(item.isSelected)
    Column {
        Text(account.provider.ifEmpty { nameText("", account.name) }, style = MaterialTheme.typography.bodyLarge)
        if (account.provider.isNotEmpty() && account.name.isNotEmpty()) {
            Text(
                account.name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (item.isKnown) {
            Text(
                "Already in your vault",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
            )
        }
    }
}

@Composable
private fun Unusable(entries: List<ExportedEntry.Unusable>) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle("Cannot be imported")
    RowGroup {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp))
            InfoRow(
                Res.drawable.ic_error,
                nameText(entry.provider, entry.name),
                entry.problem.shortText,
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
    Text(
        "Keep these in Google Authenticator, or set up two-factor login again at the provider.",
        Modifier.padding(horizontal = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
