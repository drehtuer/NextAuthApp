package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.ui.common.IconAction
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.LocalFieldWindow
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.OneLine
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_back
import de.drehtuer.nextauth.ui.icons.ic_close
import de.drehtuer.nextauth.ui.icons.ic_search

private const val FIELD = "Search all folders"

/** The list while the user [searches][search]. */
@Composable
internal fun SearchScreen(model: EntryListModel, vault: Vault, search: TextFieldState, actions: EntryListActions) {
    val text = search.text.trim().toString()
    val items = remember(vault, text) { vault.foundItems(text) }
    Scaffold(topBar = { SearchBar(search, model::stepBack) }) { padding ->
        val content = Modifier.padding(padding).imePadding()
        when {
            text.isEmpty() -> QuietText(
                "Finds providers, accounts and notes in every folder.",
                content.padding(24.dp, 16.dp),
            )
            items.any { it is ListItem.Row } -> Box(content) { Entries(model, items, actions) }
            else -> Box(content.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp)) {
                LargeCard(
                    Res.drawable.ic_search,
                    Notice("Nothing found for “$text”", "Entries in the recycle bin are not searched."),
                )
            }
        }
    }
}

@Composable
private fun SearchBar(search: TextFieldState, onClose: () -> Unit) = Row(
    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    IconAction(Res.drawable.ic_back, "Close the search", onClick = onClose)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .weight(1f)
            .padding(start = 4.dp, end = 4.dp)
            .background(colors.surfaceContainer, CircleShape)
            .heightIn(min = 48.dp)
            .padding(start = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LocalFieldWindow.current()
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        // Coming back from an entry, the results are more important than the keyboard.
        LaunchedEffect(search) { if (search.text.isEmpty()) focus.requestFocus() }
        val style = MaterialTheme.typography.bodyLarge
        BasicTextField(
            search,
            Modifier.weight(1f).padding(vertical = 12.dp).focusRequester(focus).semantics {
                contentDescription = FIELD
            },
            textStyle = style.copy(color = colors.onSurface),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.primary),
            decorator = { field ->
                Box {
                    if (search.text.isEmpty()) OneLine(FIELD, color = colors.onSurfaceVariant, style = style)
                    field()
                }
            },
        )
        if (search.text.isNotEmpty()) {
            IconAction(Res.drawable.ic_close, "Clear") {
                search.clearText()
                focus.requestFocus()
                // The field can still have the focus after the keyboard was closed.
                keyboard?.show()
            }
        }
    }
}

@Composable
internal fun FoundText(count: Int) = QuietText(entriesText(count), Modifier.padding(horizontal = 8.dp))

@Composable
private fun QuietText(text: String, modifier: Modifier) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
)
