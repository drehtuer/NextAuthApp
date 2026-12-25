package de.drehtuer.nextauth.ui.sync

import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.sync.SyncState
import de.drehtuer.nextauth.domain.sync.SyncStatus
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.recentTimeText
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_cloud
import de.drehtuer.nextauth.ui.icons.ic_sync
import de.drehtuer.nextauth.ui.icons.ic_sync_failed
import de.drehtuer.nextauth.ui.icons.ic_sync_offline
import de.drehtuer.nextauth.ui.icons.ic_sync_ok
import de.drehtuer.nextauth.ui.icons.ic_sync_question
import de.drehtuer.nextauth.ui.icons.ic_sync_signed_out
import de.drehtuer.nextauth.ui.icons.ic_sync_waiting
import kotlin.time.Instant
import org.jetbrains.compose.resources.DrawableResource

internal const val NEXTCLOUD = "Nextcloud"
internal const val CONNECT_NEXTCLOUD = "Connect Nextcloud"
internal const val SYNCHRONISE = "Synchronise now"

/** What a status means for the user, which decides on its colours. */
internal enum class SyncMeaning { NO_COPY, DONE, RUNNING, WAITING, PROBLEM, QUESTION }

/** How a status is shown. The [spoken] text stands for the icon. */
internal class SyncLook(val meaning: SyncMeaning, val icon: DrawableResource, val notice: Notice, val spoken: String)

internal fun SyncStatus.look(now: Instant): SyncLook = when (val state = state) {
    SyncState.NotConnected -> SyncLook(
        SyncMeaning.NO_COPY,
        Res.drawable.ic_cloud,
        Notice(
            "There is no copy of your vault",
            "If this phone is lost, so are your codes. Connect your Nextcloud, or export a copy from time to time.",
        ),
        "No Nextcloud connected",
    )
    SyncState.Idle -> if (waitingChanges == 0) synced(now) else waiting(now)
    is SyncState.Syncing -> SyncLook(
        SyncMeaning.RUNNING,
        Res.drawable.ic_sync,
        Notice("Syncing…", "You can use all codes meanwhile."),
        "Nextcloud: syncing",
    )
    is SyncState.Failed -> if (state.problem == SyncProblem.UNREACHABLE) offline(now) else failed(state.problem)
    SyncState.RemoteMissing -> SyncLook(
        SyncMeaning.QUESTION,
        Res.drawable.ic_sync_question,
        Notice(
            "The file is gone from your Nextcloud",
            "$path was moved or deleted there. Upload it again from this phone?",
        ),
        "Nextcloud: file missing",
    )
    is SyncState.PassphraseNeeded -> SyncLook(
        SyncMeaning.QUESTION,
        Res.drawable.ic_sync_question,
        Notice(
            "The passphrase was changed on another device",
            "Enter the new one to go on syncing. Until then, everything works on this phone.",
        ),
        "Nextcloud: new passphrase needed",
    )
    SyncState.SignedOut -> SyncLook(
        SyncMeaning.PROBLEM,
        Res.drawable.ic_sync_signed_out,
        Notice(
            "Sign in again",
            sentences("Your Nextcloud no longer accepts this app.", "${changesAreWaiting()}.".takeIf { hasWaiting }),
        ),
        "Nextcloud: signed out",
    )
}

private fun SyncStatus.synced(now: Instant): SyncLook {
    val time = lastSuccess?.let { recentTimeText(it, now) }.orEmpty()
    return SyncLook(
        SyncMeaning.DONE,
        Res.drawable.ic_sync_ok,
        Notice("Synced", time.replaceFirstChar { it.uppercase() }),
        "Nextcloud: synced $time".trimEnd(),
    )
}

private fun SyncStatus.waiting(now: Instant) = SyncLook(
    SyncMeaning.WAITING,
    Res.drawable.ic_sync_waiting,
    Notice(
        changesAreWaiting(),
        sentences("They are on this phone, but not on your Nextcloud yet.", lastSynced(now)),
    ),
    "Nextcloud: ${changesText(waitingChanges)} waiting",
)

private fun SyncStatus.offline(now: Instant) = SyncLook(
    SyncMeaning.WAITING,
    Res.drawable.ic_sync_offline,
    Notice(
        "Offline",
        sentences(
            "${changesText(waitingChanges)} will upload later.".takeIf { hasWaiting },
            "Your codes work without a connection.",
            lastSynced(now),
        ),
    ),
    "Nextcloud: offline",
)

private fun SyncStatus.failed(problem: SyncProblem) =
    SyncLook(SyncMeaning.PROBLEM, Res.drawable.ic_sync_failed, problem.notice(path), "Nextcloud: sync failed")

private val SyncStatus.hasWaiting: Boolean get() = waitingChanges > 0

private fun SyncStatus.changesAreWaiting() =
    "${changesText(waitingChanges)} ${if (waitingChanges == 1) "is" else "are"} waiting"

private fun SyncStatus.lastSynced(now: Instant) = lastSuccess?.let { "Last synced ${recentTimeText(it, now)}." }

private fun sentences(vararg sentences: String?) = sentences.filterNotNull().joinToString(" ")

internal fun changesText(count: Int): String = if (count == 1) "1 change" else "$count changes"

/** The server without the scheme, which is always the same. */
internal fun serverText(serverUrl: String): String = serverUrl.removePrefix("https://")

internal val AccountName.text: String get() = "$loginName on ${serverText(serverUrl)}"
