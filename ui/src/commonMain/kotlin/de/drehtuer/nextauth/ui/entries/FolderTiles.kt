package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.OneLine
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.isFontLarge
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_folder
import java.util.UUID

/** Folders beside each other. A single one is as wide as if there was another one, unless the font is large. */
@Composable
internal fun FolderTiles(tiles: List<FolderTile>, onOpen: (UUID) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        for (tile in tiles) Tile(tile, Modifier.weight(1f)) { onOpen(tile.id) }
        if (tiles.size == 1 && !isFontLarge()) Spacer(Modifier.weight(1f))
    }

@Composable
private fun Tile(tile: FolderTile, modifier: Modifier, onOpen: () -> Unit) = Surface(
    onOpen,
    modifier.clearAndSetSemantics {
        contentDescription = "${tile.name}, ${entriesText(tile.count)}"
        role = Role.Button
        onClick {
            onOpen()
            true
        }
    },
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Row(
        Modifier.heightIn(min = 56.dp).padding(16.dp, 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        SilentIcon(Res.drawable.ic_folder, tint = MaterialTheme.colorScheme.primary)
        OneLine(tile.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            "${tile.count}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
