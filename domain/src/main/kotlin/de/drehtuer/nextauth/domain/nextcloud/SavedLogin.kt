package de.drehtuer.nextauth.domain.nextcloud

import kotlin.time.Instant

private const val STEP = "step"
private const val ENTERING = "entering"
private const val WAITING = "waiting"
private const val EXPIRED = "expired"
private const val INPUT = "input"
private const val SERVER = "server"
private const val LOGIN_URL = "loginUrl"
private const val POLL_URL = "pollUrl"
private const val POLL_TOKEN = "pollToken"
private const val STARTED_AT = "startedAt"
private const val NOT_GRANTED = "notGranted"

/**
 * This login as values that Android keeps while it ends the app in the background, so that they are never written to
 * the app's storage. A request that is on its way is lost then, so the login goes back to the step before it. The app
 * password is not part of the values.
 */
fun LoginState.toSavedValues(): Map<String, String> = when (this) {
    is LoginState.EnteringUrl -> mapOf(STEP to ENTERING, INPUT to input)
    is LoginState.Initiating -> LoginState.EnteringUrl(serverUrl).toSavedValues()
    is LoginState.WaitingForBrowser -> mapOf(
        STEP to WAITING,
        SERVER to serverUrl,
        LOGIN_URL to start.loginUrl,
        POLL_URL to start.pollUrl,
        POLL_TOKEN to start.pollToken,
        STARTED_AT to startedAt.toEpochMilliseconds().toString(),
        NOT_GRANTED to notGranted.toString(),
    )
    is LoginState.Polling -> LoginState.WaitingForBrowser(serverUrl, start, startedAt).toSavedValues()
    is LoginState.Expired -> mapOf(STEP to EXPIRED, SERVER to serverUrl)
    // These belong to an app password, which is not saved, or need nothing any more.
    is LoginState.ChoosingPath,
    is LoginState.CheckingPath,
    is LoginState.ExistingVault,
    is LoginState.Done,
    LoginState.Cancelled,
    -> emptyMap()
}

/** The login to continue with after a restart, or null if [values] contain none. */
fun savedLogin(values: Map<String, String>): LoginState? = when (values[STEP]) {
    ENTERING -> values[INPUT]?.let { LoginState.EnteringUrl(it) }
    WAITING -> savedWaiting(values)
    EXPIRED -> values[SERVER]?.let { LoginState.Expired(it) }
    else -> null
}

private fun savedWaiting(values: Map<String, String>): LoginState? {
    val loginUrl = values[LOGIN_URL]
    val pollUrl = values[POLL_URL]
    val pollToken = values[POLL_TOKEN]
    val start = if (loginUrl == null ||
        pollUrl == null ||
        pollToken == null
    ) {
        null
    } else {
        LoginStart(loginUrl, pollUrl, pollToken)
    }
    val server = values[SERVER]
    val startedAt = values[STARTED_AT]?.toLongOrNull()?.let(Instant::fromEpochMilliseconds)
    return if (server == null || start == null || startedAt == null) {
        null
    } else {
        LoginState.WaitingForBrowser(server, start, startedAt, notGranted = values[NOT_GRANTED].toBoolean())
    }
}
