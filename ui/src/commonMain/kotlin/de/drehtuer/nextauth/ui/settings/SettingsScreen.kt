package de.drehtuer.nextauth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.ui.common.Choices
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SuccessBanner
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.entries.FailureBanner
import de.drehtuer.nextauth.ui.entries.RECYCLE_BIN
import de.drehtuer.nextauth.ui.entries.entriesText
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_delete
import de.drehtuer.nextauth.ui.icons.ic_export
import de.drehtuer.nextauth.ui.icons.ic_fingerprint
import de.drehtuer.nextauth.ui.icons.ic_info
import de.drehtuer.nextauth.ui.icons.ic_key
import de.drehtuer.nextauth.ui.icons.ic_licences
import de.drehtuer.nextauth.ui.lock.title
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.sync.SyncSheet

private const val TITLE = "Settings"
private const val LOCK_TIME = "Lock after leaving the app"

/**
 * @param onOpen leads to another screen
 * @param onExport lets the user choose the place for a copy with this name
 */
@Composable
internal fun SettingsScreen(
    model: SettingsModel,
    version: String,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    onExport: (String) -> Unit,
) {
    if (model.disconnect.isRunning) {
        Waiting("Disconnecting…", title = TITLE)
    } else {
        Content(model, version, onBack, onOpen, onExport)
    }
    if (model.sync.isOpen) {
        SyncSheet(model.sync, onConnect = { onOpen(Screen.Connect(hasVault = true)) }) { onExport(model.startCopy()) }
    }
}

@Composable
private fun Content(
    model: SettingsModel,
    version: String,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    onExport: (String) -> Unit,
) = ScreenFrame(TITLE, onBack) {
    val settings by model.settings.collectAsState()
    val vault by model.vault.collectAsState()
    model.copy?.let { CopyBanner(it) }
    DisconnectBanner(model.disconnect)
    FailureBanner(model.saving)
    Section("Unlocking") {
        SettingRow(Res.drawable.ic_fingerprint, "Quick unlock", model.quickUnlock.title) {
            onOpen(Screen.QuickUnlockSetup(isFirst = false))
        }
        Line()
        SettingRow(Res.drawable.ic_key, CHANGE_PASSPHRASE) { onOpen(Screen.ChangePassphrase) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(LOCK_TIME, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Choices(LOCK_TIME, LockTime.entries, settings.lockTime, { it.text }, model::setLockTime)
    }
    NextcloudSection(model.sync, model.disconnect) { onOpen(Screen.Connect(hasVault = true)) }
    Section("Vault") {
        SettingRow(Res.drawable.ic_export, "Export a copy", "An encrypted KeePass file") {
            onExport(model.startCopy())
        }
        Line()
        SettingRow(Res.drawable.ic_delete, RECYCLE_BIN, entriesText(vault?.recycledEntries().orEmpty().size)) {
            onOpen(Screen.RecycleBin(isFromSettings = true))
        }
    }
    Section("About") {
        SettingRow(Res.drawable.ic_licences, LICENCES, "NextAuth is free software, GPL-3.0") {
            onOpen(Screen.Licences)
        }
        Line()
        InfoRow(
            Res.drawable.ic_info,
            "Version",
            modifier = Modifier.semantics(mergeDescendants = true) {},
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Text(
                version,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun CopyBanner(copy: CopyOutcome) = if (copy.isSaved) {
    SuccessBanner(Notice("A copy was saved", "${copy.name} opens with the passphrase you use now."))
} else {
    ProblemBanner(Notice("The copy was not saved", "Choose another place."))
}

private val LockTime.text: String
    get() = when (this) {
        LockTime.IMMEDIATELY -> "At once"
        LockTime.ONE_MINUTE -> "1 minute"
        LockTime.FIVE_MINUTES -> "5 minutes"
    }
