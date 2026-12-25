package de.drehtuer.nextauth.domain.nextcloud

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull

/** The access to the user's Nextcloud. The text form leaves out who the user is and the [appPassword]. */
data class NextcloudAccount(val serverUrl: String, val loginName: String, val appPassword: String) {
    override fun toString(): String = "NextcloudAccount(serverUrl=$serverUrl)"
}

/** Server and user of an account. The text form leaves out who the user is. */
data class AccountName(val serverUrl: String, val loginName: String) {
    override fun toString(): String = "AccountName(serverUrl=$serverUrl)"
}

/** A started login: the page to open in the browser, and where to ask for the result. Both contain a secret. */
data class LoginStart(val loginUrl: String, val pollUrl: String, val pollToken: String) {
    override fun toString(): String = "LoginStart(hidden)"
}

/** Why the login does not continue. */
enum class LoginProblem {
    EMPTY_ADDRESS,
    MALFORMED_ADDRESS,

    /** The user entered another scheme than HTTPS, or the server names an address without it. */
    NOT_HTTPS,

    /** The server answers, but not like a Nextcloud. */
    NOT_NEXTCLOUD,
    UNREACHABLE,

    /** The phone does not trust the server's certificate, or it belongs to another server. */
    UNTRUSTED_CERTIFICATE,
    SERVER_ERROR,
}

sealed interface StartResult {
    data class Started(val start: LoginStart) : StartResult

    data class Failed(val problem: LoginProblem) : StartResult
}

sealed interface PollResult {
    /** The user has granted access. The server tells this only once. */
    data class Granted(val account: NextcloudAccount) : PollResult

    /** Not granted yet. The server answers the same if the login has expired. */
    data object NotYet : PollResult

    data class Failed(val problem: LoginProblem) : PollResult
}

/** Nextcloud's Login Flow v2, in which the user logs in in the browser and the app gets a password of its own. */
interface LoginFlowService {
    suspend fun start(serverUrl: String): StartResult

    suspend fun poll(start: LoginStart): PollResult

    /** Deletes the app password on the server. True if it is no longer valid, also if it was not before. */
    suspend fun revoke(account: NextcloudAccount): Boolean
}

/** Like [LoginFlowService.revoke], but a server that does not answer cannot keep the user waiting. */
internal suspend fun LoginFlowService.revokeInTime(account: NextcloudAccount): Boolean =
    withTimeoutOrNull(REVOKE_TIME) { revoke(account) } ?: false

private val REVOKE_TIME = 15.seconds
