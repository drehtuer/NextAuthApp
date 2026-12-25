package de.drehtuer.nextauth.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import de.drehtuer.nextauth.domain.sync.LeftAccess
import de.drehtuer.nextauth.domain.sync.SyncState
import de.drehtuer.nextauth.domain.sync.SyncStatus
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.common.recentTimeText
import de.drehtuer.nextauth.ui.connect.loginLeftNotice
import de.drehtuer.nextauth.ui.entries.failureNotice
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_close
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.icons.ic_login
import de.drehtuer.nextauth.ui.icons.ic_sync
import de.drehtuer.nextauth.ui.sync.CONNECT_NEXTCLOUD
import de.drehtuer.nextauth.ui.sync.NEXTCLOUD
import de.drehtuer.nextauth.ui.sync.SYNCHRONISE
import de.drehtuer.nextauth.ui.sync.SyncMeaning
import de.drehtuer.nextauth.ui.sync.SyncModel
import de.drehtuer.nextauth.ui.sync.changesText
import de.drehtuer.nextauth.ui.sync.iconColor
import de.drehtuer.nextauth.ui.sync.look
import de.drehtuer.nextauth.ui.sync.text
import de.drehtuer.nextauth.ui.theme.LocalSyncColors
import kotlin.time.Instant

/** What became of the last attempt to disconnect, if the user has to know it. */
@Composable
internal fun DisconnectBanner(model: DisconnectModel) {
    val leftAccess by model.leftAccess.collectAsState()
    when {
        model.hasFailed -> ProblemBanner(ChangeResult.FAILED.failureNotice, "Try again", model::disconnect)
        leftAccess == LeftAccess.LOGIN -> WarningBanner(loginLeftNotice)
        leftAccess == LeftAccess.CONNECTION -> WarningBanner(
            Notice(
                "Disconnected on this phone only",
                "Your Nextcloud could not be reached. Revoke the access of NextAuth there under Settings, Security, " +
                    "Devices & sessions.",
            ),
        )
    }
}

/** @param onConnect connects for the first time, or signs in again */
@Composable
internal fun NextcloudSection(sync: SyncModel, disconnect: DisconnectModel, onConnect: () -> Unit) {
    val status by sync.status.collectAsState()
    Section(NEXTCLOUD) {
        if (status.state == SyncState.NotConnected) {
            SettingRow(
                Res.drawable.ic_cloud,
                CONNECT_NEXTCLOUD,
                "There is no copy of your vault yet",
                MaterialTheme.colorScheme.primary,
                onConnect,
            )
        } else {
            StatusRow(status, sync.now(), sync::open)
            Line()
            if (status.state == SyncState.SignedOut) {
                ActionRow(Res.drawable.ic_login, "Sign in", onConnect)
            } else {
                ActionRow(Res.drawable.ic_sync, SYNCHRONISE, sync::synchronise)
            }
            Line()
            ActionRow(Res.drawable.ic_close, "Disconnect", disconnect::ask, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (disconnect.isAsking) DisconnectQuestion(disconnect, status.waitingChanges)
}

/** The status in words. A tap tells more, and what can be done. */
@Composable
private fun StatusRow(status: SyncStatus, now: Instant, onClick: () -> Unit) {
    val look = status.look(now)
    val time = status.lastSuccess
    val isSynced = look.meaning == SyncMeaning.DONE
    InfoRow(
        look.icon,
        if (isSynced && time != null) "Synced ${recentTimeText(time, now)}" else look.notice.title,
        status.account?.text,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        if (isSynced) LocalSyncColors.current.ok else look.meaning.iconColor,
    )
}

@Composable
private fun DisconnectQuestion(model: DisconnectModel, waitingChanges: Int) = Question(
    "Disconnect from Nextcloud?",
    "Disconnect",
    model::disconnect,
    model::cancel,
    "Stay connected",
) {
    Text("The vault stays on this phone, and the file stays on your Nextcloud. They are no longer kept the same.")
    if (waitingChanges > 0) {
        val isOne = waitingChanges == 1
        val verb = if (isOne) "is" else "are"
        val subject = if (isOne) "It reaches" else "They reach"
        WarningBanner(
            Notice(
                "${changesText(waitingChanges)} $verb not on Nextcloud yet",
                "$subject it only if you connect again.",
            ),
        )
    }
}
