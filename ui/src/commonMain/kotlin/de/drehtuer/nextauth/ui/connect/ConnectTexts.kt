package de.drehtuer.nextauth.ui.connect

import de.drehtuer.nextauth.domain.nextcloud.ConnectProblem
import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.sync.UNTRUSTED
import de.drehtuer.nextauth.ui.sync.UNTRUSTED_REASONS
import de.drehtuer.nextauth.ui.sync.notice
import de.drehtuer.nextauth.ui.sync.serverText
import de.drehtuer.nextauth.ui.vault.notice

internal val LoginProblem.text: String
    get() = when (this) {
        LoginProblem.EMPTY_ADDRESS -> "Enter the address of your Nextcloud"
        LoginProblem.MALFORMED_ADDRESS -> "This is not an address. It looks like cloud.example.org"
        LoginProblem.NOT_HTTPS -> "Only https is supported, because http is not encrypted"
        LoginProblem.NOT_NEXTCLOUD ->
            "There is no Nextcloud at this address. Check the spelling, and add a folder such as /nextcloud if you " +
                "use one."
        LoginProblem.UNREACHABLE -> "The server cannot be reached. Check the address and your connection."
        LoginProblem.UNTRUSTED_CERTIFICATE -> "$UNTRUSTED. $UNTRUSTED_REASONS"
        LoginProblem.SERVER_ERROR -> "Your Nextcloud reported an error. Try again later."
    }

internal const val ACCESS_LEFT = "Your Nextcloud could not be reached, so NextAuth still has access there. Revoke it " +
    "in Nextcloud under Settings, Security, Devices & sessions."

internal val loginLeftNotice = Notice("The login is cancelled", ACCESS_LEFT)

/** Tells that the login at the address [entered] has led to the [server]. */
internal fun otherAddressNotice(entered: String, server: String) = Notice(
    "Your Nextcloud uses another address",
    "You entered ${serverText(entered)}. The file goes to ${serverText(server)}. Go on only if you know this address.",
)

/** Tells that the [server] does not accept the app password. */
internal fun signInNotice(server: String) = Notice(
    "Sign in to Nextcloud again",
    "${serverText(server)} no longer accepts this app. Your vault stays on this phone, and the file stays where it is.",
)

/** What to say above the fields, or null if the problem belongs to a field. */
internal fun ConnectProblem.notice(path: RemotePath?, server: String, isPhoneEmpty: Boolean): Notice? = when (this) {
    ConnectProblem.InvalidPath, ConnectProblem.WrongPassphrase -> null
    ConnectProblem.NoVault ->
        Notice("There is no vault at this place", "Check the path, or create a new vault first.")
    ConnectProblem.AccessRejected -> signInNotice(server)
    is ConnectProblem.Other -> problem.ofFile.takeIf { isPhoneEmpty }?.notice ?: problem.notice(path, true)
}

/** The other texts are about a phone that has a vault itself. */
private val SyncProblem.ofFile: DecodeProblem?
    get() = when (this) {
        SyncProblem.DAMAGED_FILE -> DecodeProblem.DAMAGED
        SyncProblem.NOT_A_VAULT -> DecodeProblem.UNKNOWN_FORMAT
        SyncProblem.TOO_MUCH_MEMORY -> DecodeProblem.TOO_MUCH_MEMORY
        SyncProblem.TOO_SLOW -> DecodeProblem.TOO_SLOW
        else -> null
    }
