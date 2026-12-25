package de.drehtuer.nextauth.ui.sync

import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.ui.common.Notice

/** What to say about a certificate, whose exact problem the app does not know. */
internal const val UNTRUSTED = "The server’s certificate is not trusted"
internal const val UNTRUSTED_REASONS =
    "It has expired, is for another address, or this phone does not know who issued it."

/** Why something with the file at [path] did not work. While [connecting][isConnecting], nothing is tried again. */
internal fun SyncProblem.notice(path: RemotePath?, isConnecting: Boolean = false): Notice {
    val later = if (isConnecting) "Try again later." else "NextAuth tries again later."
    return when (this) {
        SyncProblem.UNREACHABLE -> Notice("The server cannot be reached", "Check your connection.")
        SyncProblem.UNTRUSTED_CERTIFICATE -> Notice(UNTRUSTED, UNTRUSTED_REASONS)
        SyncProblem.BUSY -> Notice("Other devices are changing the file", later)
        SyncProblem.SERVER_STORAGE_FULL -> Notice(
            "Your Nextcloud has no space left",
            "Free some space there. Your vault on this phone is complete.",
        )
        SyncProblem.SERVER_ERROR -> Notice("Your Nextcloud reported an error", later)
        SyncProblem.NOT_A_VAULT -> Notice(
            "There is something else at this place",
            "$path on your Nextcloud is not a vault. It was not changed.",
        )
        SyncProblem.DAMAGED_FILE -> Notice(
            "The file on your Nextcloud is damaged",
            "It was not changed. Your vault on this phone is complete.",
        )
        SyncProblem.TOO_MUCH_MEMORY -> Notice(
            "The file on your Nextcloud needs too much memory",
            "Its settings ask for more than this phone gives an app. Lower them in your KeePass app.",
        )
        SyncProblem.TOO_SLOW -> Notice(
            "The file on your Nextcloud takes too long to open",
            "It was not changed. Your vault on this phone is complete. If you use another KeePass app, lower the " +
                "settings of the file there.",
        )
        SyncProblem.PHONE_STORAGE_FULL ->
            Notice("The phone’s storage is full", "Free some space and try again. Nothing is lost.")
        SyncProblem.PHONE_STORAGE_FAILED ->
            Notice("The phone could not write the file", "Try again. Nothing is lost.")
    }
}
