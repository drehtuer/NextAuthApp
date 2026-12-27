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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.usedFolder
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.SectionTitle
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.TonalButton
import de.drehtuer.nextauth.ui.common.TopBar
import de.drehtuer.nextauth.ui.common.VaultChange
import de.drehtuer.nextauth.ui.common.isFontLarge
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_add
import de.drehtuer.nextauth.ui.icons.ic_folder
import de.drehtuer.nextauth.ui.icons.ic_keyboard
import de.drehtuer.nextauth.ui.icons.ic_lock
import de.drehtuer.nextauth.ui.icons.ic_move
import de.drehtuer.nextauth.ui.icons.ic_phone
import de.drehtuer.nextauth.ui.icons.ic_scan
import de.drehtuer.nextauth.ui.icons.ic_search
import de.drehtuer.nextauth.ui.icons.ic_star
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.settings.copyName
import de.drehtuer.nextauth.ui.sync.SyncIcon
import de.drehtuer.nextauth.ui.sync.SyncSheet
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** How often the countdown is drawn. */
private val STEP = 200.milliseconds

internal const val RECYCLE_BIN = "Recycle bin"

private const val APP_NAME = "NextAuth"

/** What starts each way to add an entry. */
internal class AddActions(
    val onScan: () -> Unit,
    val onImage: () -> Unit,
    val onType: () -> Unit,
    val onImport: () -> Unit,
)

/**
 * What the user can do in the list apart from its entries.
 *
 * @property onOpen leads to another screen
 * @property onExport lets the user choose the place for a copy with this name
 */
internal class EntryListActions(
    val add: AddActions,
    val onDetails: (VaultEntry) -> Unit,
    val onOpen: (Screen) -> Unit,
    val onExport: (String) -> Unit,
    val onLock: () -> Unit,
    val onCopy: (String) -> Unit,
)

@Composable
internal fun EntryListScreen(model: EntryListModel, actions: EntryListActions) {
    // It is null for a moment after locking.
    val vault = model.vault.collectAsState().value ?: return
    val order = model.settings.collectAsState().value.sortOrder
    val folder = model.position.folderIn(vault)
    val search = model.position.search
    val selected = model.selection.selected
    when {
        selected != null -> SelectionScreen(model, vault, folder, order, selected)
        search != null -> SearchScreen(model, vault, search, actions)
        else -> FolderScreen(model, vault, folder, order, actions)
    }
    FolderDialogs(model.folders, vault)
    if (model.sorting.isOpen) SortSheet(model.sorting, order)
    if (model.sync.isOpen) {
        SyncSheet(model.sync, onConnect = { actions.onOpen(Screen.Connect(hasVault = true)) }) {
            actions.onExport(copyName(model.sync.now()))
        }
    }
}

@Composable
private fun FolderScreen(
    model: EntryListModel,
    vault: Vault,
    folder: VaultFolder,
    order: SortOrder,
    actions: EntryListActions,
) {
    val columns = if (isFontLarge()) 1 else 2
    val items = remember(vault, folder, order, columns) { vault.folderItems(folder.id, order, columns) }
    var isAdding by remember { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        val news = model.takeNews()?.content ?: return@LaunchedEffect
        messages.showSnackbar("${news.title} added. Enter this code on the website.")
    }
    val isTopLevel = folder == vault.topLevel
    val isUnused = isTopLevel && items.isEmpty()
    Scaffold(
        topBar = {
            val above = vault.usedFolder(folder.parent)?.takeIf { it != vault.topLevel }
            TopBar(
                if (isTopLevel) APP_NAME else folder.name,
                if (isTopLevel) null else model::stepBack,
                backLabel = "Back to ${above?.name ?: APP_NAME}",
            ) {
                SyncIcon(model.sync)
                IconAction(Res.drawable.ic_search, "Search", onClick = model::startSearch)
                IconAction(Res.drawable.ic_lock, "Lock now", onClick = actions.onLock)
                MoreMenu(
                    menuItems(
                        model,
                        vault,
                        folder,
                        hasEntries = items.any {
                            it is ListItem.Row && !it.isOnTop
                        },
                        actions,
                    ),
                )
            }
        },
        snackbarHost = { SnackbarHost(messages) { Snackbar(it, shape = MaterialTheme.shapes.small) } },
        floatingActionButton = { if (!isUnused) AddButton { isAdding = true } },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ListFailure(model.change)
            when {
                isUnused -> EmptyVault(actions)
                items.isEmpty() -> EmptyFolder(canMove = vault.listedEntries().isNotEmpty()) {
                    model.selection.startFor(folder.id)
                }
                // Each folder begins at its top.
                else -> key(folder.id) { Entries(model, items, actions) }
            }
        }
    }
    if (isAdding) AddSheet(actions.add) { isAdding = false }
}

/** Says above the list that a change was not saved. */
@Composable
internal fun ListFailure(change: VaultChange) {
    if (change.failure != null) Box(Modifier.padding(16.dp, 8.dp)) { FailureBanner(change) }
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

@Composable
private fun EmptyVault(actions: EntryListActions) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp),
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
        TonalButton(IMPORT_FROM_GOOGLE, icon = Res.drawable.ic_phone, onClick = actions.add.onImport)
        PlainButton("Type the key", icon = Res.drawable.ic_keyboard, onClick = actions.add.onType)
    }
    PlainButton(RECYCLE_BIN) { actions.onOpen(Screen.RecycleBin()) }
}

/** @param canMove whether there are entries that can be moved here with [onMove] */
@Composable
private fun EmptyFolder(canMove: Boolean, onMove: () -> Unit) =
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp)) {
        LargeCard(
            Res.drawable.ic_folder,
            Notice("This folder is empty", "Add an entry here, or move some from another folder."),
        ) { if (canMove) TonalButton("Move entries here", Modifier, Res.drawable.ic_move, onMove) }
    }

/** The [items], of which one can have its code visible. */
@Composable
internal fun Entries(model: EntryListModel, items: List<ListItem>, actions: EntryListActions) {
    LaunchedEffect(model.revealed) {
        while (model.revealed != null) {
            model.tick()
            delay(STEP)
        }
    }
    // An entry that was just added is visible with its code, below what is before it.
    val first = remember(model) { items.indexOfFirst { it is ListItem.Row && it.place == model.revealed } - 1 }
    ItemList(items, rememberLazyListState(first.coerceAtLeast(0)), model::openFolder) { item ->
        val code = model.codeOf(item.entry, item.isOnTop)
        EntryRow(
            item.entry.content,
            code,
            isCopied = code != null && model.isCopied(code),
            onToggle = { model.toggle(item.entry, item.isOnTop) },
            onCopy = { if (code != null) actions.onCopy(model.copy(code)) },
            onDetails = { actions.onDetails(item.entry) },
            folder = item.folder,
            // Only what is at its regular place in the open folder can be selected.
            onSelect = { model.select(item.entry) }.takeUnless { item.isOnTop || model.position.search != null },
        )
    }
}

/** The [items] below each other, where the caller decides how an entry looks. */
@Composable
internal fun ItemList(
    items: List<ListItem>,
    state: LazyListState = rememberLazyListState(),
    onFolder: (UUID) -> Unit = {},
    row: @Composable (ListItem.Row) -> Unit,
) = LazyColumn(
    Modifier.fillMaxSize(),
    state,
    // The last entry can be scrolled above the button.
    PaddingValues(16.dp, 8.dp, 16.dp, 104.dp),
) {
    itemsIndexed(items, { _, item -> item.key }) { index, item ->
        Box(Modifier.padding(top = item.gapBelow(items.getOrNull(index - 1)))) {
            when (item) {
                ListItem.FavouritesTitle -> SectionTitle("Favourites", Res.drawable.ic_star)
                ListItem.FoldersTitle -> SectionTitle("Folders")
                ListItem.EntriesTitle -> SectionTitle("Entries")
                is ListItem.Found -> FoundText(item.count)
                is ListItem.Folders -> FolderTiles(item.tiles, onFolder)
                is ListItem.Row -> InGroup(item.isFirst, item.isLast) { row(item) }
            }
        }
    }
}

private fun ListItem.gapBelow(previous: ListItem?): Dp = when {
    previous == null -> 0.dp
    this is ListItem.Row && !isFirst -> 0.dp
    this is ListItem.FoldersTitle || this is ListItem.EntriesTitle -> 16.dp
    else -> 8.dp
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
