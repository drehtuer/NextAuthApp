package de.drehtuer.nextauth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.AppLogo
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SectionTitle

internal const val LICENCES = "Licences"

@Composable
internal fun LicencesScreen(onBack: () -> Unit) = ScreenFrame(LICENCES, onBack) {
    RowGroup { LicenceRow("NextAuth", "GPL-3.0") { AppLogo(Modifier.size(40.dp)) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Libraries")
        RowGroup { for (library in libraries) LicenceRow(library.name, library.licence) }
    }
}

@Composable
private fun LicenceRow(name: String, licence: String, icon: @Composable () -> Unit = {}) = Row(
    Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .padding(16.dp, 8.dp)
        .semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    icon()
    Column {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(
            licence,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
