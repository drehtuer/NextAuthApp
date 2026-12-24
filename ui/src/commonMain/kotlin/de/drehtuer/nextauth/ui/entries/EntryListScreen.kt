package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.listedEntries
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** How often the countdown is drawn. */
private val STEP = 200.milliseconds

/** What the user can do in the list apart from its entries. */
internal class EntryListActions(
    val onScan: () -> Unit,
    val onType: () -> Unit,
    val onDetails: (VaultEntry) -> Unit,
    val onRecycleBin: () -> Unit,
    val onLock: () -> Unit,
    val onCopy: (String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryListScreen(model: EntryListModel, actions: EntryListActions) {
    val vault by model.vault.collectAsState()
    val entries = remember(vault) { vault?.listedEntries().orEmpty() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NextAuth", Modifier.semantics { heading() }) },
                actions = {
                    if (entries.isNotEmpty()) AddMenu(actions)
                    TextButton(actions.onLock) { Text("Lock") }
                },
            )
        },
    ) { padding ->
        if (entries.isEmpty()) {
            EmptyVault(actions, Modifier.padding(padding))
        } else {
            Entries(model, entries, actions, padding)
        }
    }
}

/** The ways to add an entry. */
@Composable
private fun AddMenu(actions: EntryListActions) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TextButton({ isOpen = true }) { Text("Add") }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem({ Text("Scan a QR code") }, actions.onScan)
            DropdownMenuItem({ Text("Type the key") }, actions.onType)
        }
    }
}

@Composable
private fun EmptyVault(actions: EntryListActions, modifier: Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("There are no entries yet.")
        Button(actions.onScan, Modifier.fillMaxWidth()) { Text("Scan a QR code") }
        OutlinedButton(actions.onType, Modifier.fillMaxWidth()) { Text("Type the key") }
        RecycleBinButton(actions)
    }
}

@Composable
private fun RecycleBinButton(actions: EntryListActions) =
    TextButton(actions.onRecycleBin, Modifier.fillMaxWidth()) { Text("Recycle bin") }

@Composable
private fun Entries(
    model: EntryListModel,
    entries: List<VaultEntry>,
    actions: EntryListActions,
    padding: PaddingValues,
) {
    LaunchedEffect(model.revealed) {
        while (model.revealed != null) {
            model.tick()
            delay(STEP)
        }
    }
    // An entry that was just added is visible with its code.
    val first = remember(model) { entries.indexOfFirst { it.id == model.revealed }.coerceAtLeast(0) }
    LazyColumn(state = rememberLazyListState(first), contentPadding = padding) {
        items(entries, key = { it.id.toString() }) { entry ->
            val code = model.codeOf(entry)
            EntryRow(
                entry.content,
                code,
                isCopied = code != null && model.isCopied(code),
                onToggle = { model.toggle(entry) },
                onCopy = { if (code != null) actions.onCopy(model.copy(code)) },
                onDetails = { actions.onDetails(entry) },
            )
            HorizontalDivider()
        }
        item { RecycleBinButton(actions) }
    }
}
