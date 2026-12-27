package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.FolderOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.ui.common.Choices
import de.drehtuer.nextauth.ui.common.SectionTitle

/** Lets the user choose the [order] of the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortSheet(model: SortModel, order: SortOrder) = ModalBottomSheet(
    model::close,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Sort",
            Modifier.padding(horizontal = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        FailureBanner(model.saving)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Entries by")
            Choices("Entries by", EntryOrder.entries, order.entries, { it.text }) { model.change(order.by(it)) }
            Direction("Direction of the entries", order.entries == EntryOrder.ADDED, order.areEntriesDescending) {
                model.change(order.copy(areEntriesDescending = it))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Folders by")
            Choices("Folders by", FolderOrder.entries, order.folders, { it.text }) { model.change(order.by(it)) }
            Direction("Direction of the folders", order.folders == FolderOrder.CREATED, order.areFoldersDescending) {
                model.change(order.copy(areFoldersDescending = it))
            }
        }
        Text(
            "Favourites are always sorted by provider and account.",
            Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Direction(label: String, isDate: Boolean, isDescending: Boolean, onSelect: (Boolean) -> Unit) {
    val options = if (isDate) listOf(true, false) else listOf(false, true)
    Choices(label, options, isDescending, { directionText(isDate, it) }, onSelect)
}

private fun directionText(isDate: Boolean, isDescending: Boolean) = when {
    isDate -> if (isDescending) "Newest first" else "Oldest first"
    else -> if (isDescending) "Z to A" else "A to Z"
}

private val EntryOrder.text: String
    get() = when (this) {
        EntryOrder.PROVIDER -> "Provider"
        EntryOrder.ACCOUNT -> "Account"
        EntryOrder.ADDED -> "Date added"
    }

private val FolderOrder.text: String
    get() = when (this) {
        FolderOrder.NAME -> "Name"
        FolderOrder.CREATED -> "Date created"
    }
