package de.drehtuer.nextauth.domain.nextcloud

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import org.junit.jupiter.api.Test

class SavedLoginTest {
    private val server = "https://cloud.example.org"
    private val startedAt = Instant.fromEpochMilliseconds(1_800_000_000_123)
    private val waiting = LoginState.WaitingForBrowser(server, TEST_LOGIN, startedAt, notGranted = true)

    @Test
    fun `a login continues where it was`() {
        for (state in listOf(LoginState.EnteringUrl("cloud.exa"), waiting, LoginState.Expired(server))) {
            assertEquals(state, savedLogin(state.toSavedValues()))
        }
    }

    @Test
    fun `a request that was lost is repeated from the step before it`() {
        val polling = LoginState.Polling(server, TEST_LOGIN, startedAt)
        assertEquals(waiting.copy(notGranted = false), savedLogin(polling.toSavedValues()))
        assertEquals(LoginState.EnteringUrl(server), savedLogin(LoginState.Initiating(server).toSavedValues()))
    }

    @Test
    fun `a problem is not kept`() {
        val failed = waiting.copy(problem = LoginProblem.UNREACHABLE)
        assertEquals(waiting, savedLogin(failed.toSavedValues()))
    }

    @Test
    fun `the app password is never saved`() {
        for (state in listOf(
            LoginState.ChoosingPath(TEST_ACCOUNT),
            LoginState.CheckingPath(TEST_ACCOUNT, RemotePath.DEFAULT),
            LoginState.ExistingVault(TEST_ACCOUNT, RemotePath.DEFAULT, FoundVault(true, false)),
            LoginState.Done(),
            LoginState.Cancelled,
        )) {
            assertEquals(emptyMap(), state.toSavedValues())
        }
        val renewing = LoginState.Polling(server, TEST_LOGIN, startedAt, renewed = TEST_ACCOUNT)
        assertEquals(false, TEST_ACCOUNT.appPassword in renewing.toSavedValues().values)
    }

    @Test
    fun `incomplete values contain no login`() {
        assertNull(savedLogin(emptyMap()))
        for (state in listOf(LoginState.EnteringUrl("cloud.exa"), waiting, LoginState.Expired(server))) {
            val values = state.toSavedValues()
            for (key in values.keys - "notGranted") assertNull(savedLogin(values - key), key)
        }
        assertNull(savedLogin(waiting.toSavedValues() + ("startedAt" to "yesterday")))
        assertNull(savedLogin(waiting.toSavedValues() + ("step" to "other")))
    }
}
