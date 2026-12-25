package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.AppLogo
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.FrameWithoutBar
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.TonalButton
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.icons.ic_file

@Composable
internal fun FirstStartScreen(onCreate: () -> Unit, onNextcloud: () -> Unit, onFile: () -> Unit) = FrameWithoutBar(
    bottom = {
        MainButton("Create a new vault", onClick = onCreate)
        TonalButton("Open one from Nextcloud", Res.drawable.ic_cloud, onNextcloud)
        EdgeButton("Open a KeePass file", icon = Res.drawable.ic_file, onClick = onFile)
    },
) {
    AppLogo(Modifier.size(72.dp))
    Text(
        "Your login codes, in a file you own",
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
    )
    Text(
        "NextAuth keeps your codes in one encrypted KeePass file. It works offline, and a copy can live on your own " +
            "Nextcloud.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}
