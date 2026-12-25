package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.SectionTitle
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.TopBar
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_add
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_keyboard
import de.drehtuer.nextauth.ui.icons.ic_lock
import de.drehtuer.nextauth.ui.icons.ic_more
import de.drehtuer.nextauth.ui.icons.ic_scan
import de.drehtuer.nextauth.ui.icons.ic_search
import de.drehtuer.nextauth.ui.icons.ic_star
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** How often the countdown is drawn. */
private val STEP = 200.milliseconds

private const val RECYCLE_BIN = "Recycle bin"

/** What starts each way to add an entry. */
internal class AddActions(val onScan: () -> Unit, val onImage: () -> Unit, val onType: () -> Unit)

/** What the user can do in the list apart from its entries. */
internal class EntryListActions(
    val add: AddActions,
    val onDetails: (VaultEntry) -> Unit,
    val onRecycleBin: () -> Unit,
    val onLock: () -> Unit,
    val onCopy: (String) -> Unit,
)

@Composable
internal fun EntryListScreen(model: EntryListModel, actions: EntryListActions) {
    val search = model.search
    if (search == null) FolderScreen(model, actions) else SearchScreen(model, search, actions)
}

@Composable
private fun FolderScreen(model: EntryListModel, actions: EntryListActions) {
    val vault by model.vault.collectAsState()
    val items = remember(vault) { vault?.listItems().orEmpty() }
    var isAdding by remember { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        val news = model.takeNews()?.content ?: return@LaunchedEffect
        messages.showSnackbar("${news.title} added. Enter this code on the website.")
    }
    Scaffold(
        topBar = {
            TopBar("NextAuth") {
                IconAction(Res.drawable.ic_search, "Search", onClick = model::startSearch)
                IconAction(Res.drawable.ic_lock, "Lock now", onClick = actions.onLock)
                MoreMenu(actions)
            }
        },
        snackbarHost = { SnackbarHost(messages) { Snackbar(it, shape = MaterialTheme.shapes.small) } },
        floatingActionButton = { if (items.isNotEmpty()) AddButton { isAdding = true } },
    ) { padding ->
        if (items.isEmpty()) {
            EmptyVault(actions, Modifier.padding(padding))
        } else {
            Entries(model, items, actions, Modifier.padding(padding))
        }
    }
    if (isAdding) AddSheet(actions.add) { isAdding = false }
}

@Composable
private fun AddButton(onClick: () -> Unit) = ExtendedFloatingActionButton(
    onClick,
    shape = MaterialTheme.shapes.large,
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    SilentIcon(Res.drawable.ic_add, Modifier.padding(end = 8.dp))
    Text("Add")
}

/** What is needed less often. */
@Composable
private fun MoreMenu(actions: EntryListActions) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconAction(Res.drawable.ic_more, "More") { isOpen = true }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }, shape = MaterialTheme.shapes.medium) {
            DropdownMenuItem(
                { Text(RECYCLE_BIN, style = MaterialTheme.typography.bodyLarge) },
                actions.onRecycleBin,
                leadingIcon = { SilentIcon(Res.drawable.ic_delete) },
            )
        }
    }
}

@Composable
private fun EmptyVault(actions: EntryListActions, modifier: Modifier) = Column(
    modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp),
    Arrangement.spacedBy(16.dp),
) {
    LargeCard(
        Res.drawable.ic_scan,
        Notice(
            "Add your first account",
            "Turn on two-factor login on a website. It shows a QR code: scan it here, and NextAuth creates the codes.",
        ),
    ) {
        MainButton("Scan a QR code", icon = Res.drawable.ic_scan, onClick = actions.add.onScan)
        PlainButton("Type the key", icon = Res.drawable.ic_keyboard, onClick = actions.add.onType)
    }
    PlainButton(RECYCLE_BIN, onClick = actions.onRecycleBin)
}

/** The [items], of which one can have its code visible. */
@Composable
internal fun Entries(model: EntryListModel, items: List<ListItem>, actions: EntryListActions, modifier: Modifier) {
    LaunchedEffect(model.revealed) {
        while (model.revealed != null) {
            model.tick()
            delay(STEP)
        }
    }
    // An entry that was just added is visible with its code, below what is before it.
    val first = remember(model) { items.indexOfFirst { it is ListItem.Row && it.place == model.revealed } - 1 }
    LazyColumn(
        modifier.fillMaxSize(),
        rememberLazyListState(first.coerceAtLeast(0)),
        // The last entry can be scrolled above the button.
        PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
    ) {
        items(items, key = { it.key }) { item ->
            when (item) {
                ListItem.FavouritesTitle -> SectionTitle("Favourites", Res.drawable.ic_star)
                ListItem.EntriesTitle -> SectionTitle("Entries")
                is ListItem.Found -> FoundText(item.count)
                is ListItem.Row -> Entry(model, item, actions)
            }
        }
    }
}

@Composable
private fun Entry(model: EntryListModel, item: ListItem.Row, actions: EntryListActions) =
    InGroup(item.isFirst, item.isLast) {
        val code = model.codeOf(item.entry, item.isOnTop)
        EntryRow(
            item.entry.content,
            code,
            isCopied = code != null && model.isCopied(code),
            onToggle = { model.toggle(item.entry, item.isOnTop) },
            onCopy = { if (code != null) actions.onCopy(model.copy(code)) },
            onDetails = { actions.onDetails(item.entry) },
            folder = item.folder,
        )
    }

/** A row of a group that is too long to be drawn at once. */
@Composable
private fun InGroup(isFirst: Boolean, isLast: Boolean, content: @Composable () -> Unit) {
    val round = MaterialTheme.shapes.large
    val none = CornerSize(0.dp)
    val shape = round.copy(
        if (isFirst) round.topStart else none,
        if (isFirst) round.topEnd else none,
        if (isLast) round.bottomEnd else none,
        if (isLast) round.bottomStart else none,
    )
    Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
        content()
        // Begins below the text.
        if (!isLast) HorizontalDivider(Modifier.padding(start = 72.dp))
    }
}
