package de.drehtuer.nextauth.ui.sync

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
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.sync.SyncState
import de.drehtuer.nextauth.ui.common.Banner
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.TonalButton
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.icons.ic_export
import de.drehtuer.nextauth.ui.icons.ic_key
import de.drehtuer.nextauth.ui.icons.ic_sync
import de.drehtuer.nextauth.ui.icons.ic_sync_waiting
import de.drehtuer.nextauth.ui.theme.LocalSyncColors

/** Tells how the synchronisation goes, and what the user can do. [onConnect] also leads to signing in again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SyncSheet(model: SyncModel, onConnect: () -> Unit, onExport: () -> Unit) = ModalBottomSheet(
    model::close,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val status = model.status.collectAsState().value
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Text(
            NEXTCLOUD,
            Modifier.padding(horizontal = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        StatusBanner(status.look(model.now()), isAboutPassphrase = status.state is SyncState.PassphraseNeeded)
        status.account?.takeUnless { status.state is SyncState.PassphraseNeeded }?.let {
            Text(
                it.text,
                Modifier.padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Actions(model, status.state, onConnect, onExport)
    }
}

@Composable
private fun StatusBanner(look: SyncLook, isAboutPassphrase: Boolean) {
    val colors = MaterialTheme.colorScheme
    val syncColors = LocalSyncColors.current
    val (background, foreground) = when (look.meaning) {
        SyncMeaning.NO_COPY -> colors.surfaceContainer to colors.onSurface
        SyncMeaning.DONE -> syncColors.okContainer to syncColors.onOkContainer
        SyncMeaning.RUNNING -> colors.primaryContainer to colors.onPrimaryContainer
        SyncMeaning.WAITING -> syncColors.offlineContainer to syncColors.onOfflineContainer
        SyncMeaning.PROBLEM -> colors.errorContainer to colors.onErrorContainer
        SyncMeaning.QUESTION -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    Banner(
        look.notice,
        if (isAboutPassphrase) Res.drawable.ic_key else look.icon,
        background,
        foreground,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Actions(model: SyncModel, state: SyncState, onConnect: () -> Unit, onExport: () -> Unit) = when (state) {
    SyncState.NotConnected -> {
        MainButton(CONNECT_NEXTCLOUD, icon = Res.drawable.ic_cloud, onClick = onConnect)
        PlainButton("Export a copy", icon = Res.drawable.ic_export) {
            model.close()
            onExport()
        }
    }
    is SyncState.Syncing -> Unit
    SyncState.Idle -> TonalButton(SYNCHRONISE, icon = Res.drawable.ic_sync, onClick = model::synchronise)
    is SyncState.Failed -> TonalButton(
        if (state.problem == SyncProblem.UNREACHABLE) "Try now" else SYNCHRONISE,
        icon = Res.drawable.ic_sync,
        onClick = model::synchronise,
    )
    SyncState.RemoteMissing -> {
        MainButton("Upload it again", icon = Res.drawable.ic_sync_waiting, onClick = model::uploadAgain)
        PlainButton("Not now", onClick = model::close)
    }
    is SyncState.PassphraseNeeded -> {
        SecretField(
            "New passphrase",
            model.passphrase,
            problem = "Wrong passphrase".takeIf { state.rejected && model.triedPassphrase.current != null },
            onEnter = model::enterPassphrase,
        )
        MainButton("Go on", isEnabled = model.passphrase.text.isNotEmpty(), onClick = model::enterPassphrase)
    }
    SyncState.SignedOut -> MainButton("Sign in", onClick = onConnect)
}
