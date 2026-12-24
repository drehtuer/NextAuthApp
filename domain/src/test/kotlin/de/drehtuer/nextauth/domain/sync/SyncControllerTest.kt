package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.testFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncControllerTest {
    private val hash = PassphraseHash.of("the passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")

    /** Each cycle takes a second and ends with the next of the [outcomes]. */
    private val outcomes = mutableListOf<SyncOutcome>()
    private val requests = mutableListOf<SyncRequest>()
    private val sessions = mutableListOf<VaultSession>()
    private val engine = Synchroniser { session, request ->
        requests += request
        sessions += session
        delay(1.seconds)
        outcomes.removeFirstOrNull() ?: SyncOutcome.Done
    }

    private suspend fun TestScope.phone() = SyncTestDevice(this, FakeVaultCodec(), FakeVaultRemote(), hash).also {
        it.create(Vault(listOf(testFolder("NextAuth", parent = null)), emptyList()))
    }

    private fun TestScope.controller(isConnected: Boolean = true) = SyncController(engine, backgroundScope, isConnected)

    @Test
    fun `it synchronises after unlocking, after each edit and on request`() = runTest {
        val phone = phone()
        val controller = controller()
        assertEquals(SyncState.Idle, controller.state.value)
        controller.unlocked(phone.session)
        runCurrent()
        assertEquals(SyncState.Syncing(), controller.state.value)
        advanceTimeBy(2.seconds)
        assertEquals(SyncState.Idle, controller.state.value)
        assertEquals(1, requests.size)
        phone.add("New")
        advanceTimeBy(2.seconds)
        assertEquals(2, requests.size)
        phone.session.changePassphrase(hash, newHash)
        advanceTimeBy(2.seconds)
        assertEquals(3, requests.size)
        controller.synchronise()
        advanceTimeBy(2.seconds)
        assertEquals(List(4) { SyncRequest() }, requests)
    }

    @Test
    fun `an edit during a cycle leads to one more`() = runTest {
        val phone = phone()
        val controller = controller()
        controller.unlocked(phone.session)
        runCurrent()
        repeat(3) { phone.add("Entry $it") }
        runCurrent()
        assertEquals(1, requests.size)
        assertEquals(SyncState.Syncing(again = true), controller.state.value)
        advanceTimeBy(5.seconds)
        assertEquals(2, requests.size)
        assertEquals(SyncState.Idle, controller.state.value)
    }

    @Test
    fun `locking stops the cycle, and the next session starts another`() = runTest {
        val phone = phone()
        val controller = controller()
        controller.unlocked(phone.session)
        runCurrent()
        phone.session.lock()
        runCurrent()
        assertEquals(SyncState.Idle, controller.state.value)
        controller.synchronise()
        advanceTimeBy(5.seconds)

        val before = phone.session
        phone.open()
        controller.unlocked(phone.session)
        runCurrent()
        phone.session.lock()
        phone.open()
        controller.unlocked(phone.session)
        advanceTimeBy(500)
        assertEquals(SyncState.Syncing(), controller.state.value)
        advanceTimeBy(1.seconds)
        assertEquals(SyncState.Idle, controller.state.value)
        assertFalse(before === sessions.last())
        assertEquals(phone.session, sessions.last())
    }

    @Test
    fun `the user's decisions are passed on`() = runTest {
        val controller = controller()
        outcomes += listOf(SyncOutcome.RemoteMissing, SyncOutcome.PassphraseNeeded(false), SyncOutcome.SignedOut)
        controller.unlocked(phone().session)
        advanceTimeBy(2.seconds)
        assertEquals(SyncState.RemoteMissing, controller.state.value)
        controller.uploadAgain()
        advanceTimeBy(2.seconds)
        assertEquals(SyncState.PassphraseNeeded(false), controller.state.value)
        controller.enterPassphrase(newHash)
        advanceTimeBy(2.seconds)
        assertEquals(SyncState.SignedOut, controller.state.value)
        controller.connected()
        advanceTimeBy(2.seconds)
        assertEquals(SyncState.Idle, controller.state.value)
        val expected =
            listOf(SyncRequest(), SyncRequest(uploadAgain = true), SyncRequest(passphrase = newHash), SyncRequest())
        assertEquals(expected, requests)
    }

    @Test
    fun `without an open vault no cycle runs`() = runTest {
        val controller = controller()
        controller.synchronise()
        advanceUntilIdle()
        runCurrent()
        assertEquals(SyncState.Idle, controller.state.value)
        assertEquals(emptyList(), requests)
    }

    @Test
    fun `disconnecting waits for the running cycle, and a later connection starts new`() = runTest {
        val controller = controller()
        controller.unlocked(phone().session)
        runCurrent()
        val disconnecting = launch { controller.disconnect() }
        runCurrent()
        assertEquals(SyncState.NotConnected, controller.state.value)
        assertEquals(true, disconnecting.isCompleted)
        controller.synchronise()
        advanceTimeBy(2.seconds)
        assertEquals(1, requests.size)
        controller.connected()
        controller.synchronise()
        advanceTimeBy(2.seconds)
        assertEquals(2, requests.size)
        controller.disconnect()
        controller(isConnected = false).disconnect()
    }
}
