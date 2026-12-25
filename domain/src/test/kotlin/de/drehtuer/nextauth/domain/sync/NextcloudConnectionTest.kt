package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.FakePhone
import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.nextcloud.PreviousConnection
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The connection by the scenarios of the `nextcloud-sync` spec. */
@OptIn(ExperimentalCoroutinesApi::class)
class NextcloudConnectionTest {
    private val passphrase = "the passphrase"
    private val phone = FakePhone().apply {
        store(testVault(), passphrase)
        connect()
    }
    private val remote = phone.nextcloud.remote
    private val name = AccountName(TEST_ACCOUNT.serverUrl, TEST_ACCOUNT.loginName)
    private val synced = SyncStatus(SyncState.Idle, name, RemotePath.DEFAULT, TEST_TIME)

    private suspend fun unlocked() = phone.Process().also { it.lock.unlock(passphrase) }

    private suspend fun FakePhone.Process.add(provider: String) {
        val time = phone.time
        lock.session.value?.change { vault: Vault ->
            val entry = testEntry(provider, vault.topLevel.id).copy(created = time, moved = time)
            vault.copy(entries = vault.entries + entry)
        }
    }

    @Test
    fun `without a connection nothing else is known`() = runTest {
        phone.credentials.account = null
        val process = unlocked()
        assertEquals(SyncStatus(SyncState.NotConnected), process.connection.status.value)
        assertNull(process.connection.previous())
        assertEquals(emptyList(), remote.requests)
    }

    @Test
    fun `it synchronises after unlocking and after a change`() = runTest {
        phone.time += 5.minutes
        val process = unlocked()
        assertEquals(synced.copy(lastSuccess = phone.time), process.connection.status.value)
        process.add("New")
        assertContentEquals(phone.files.vault, remote.file)
        assertEquals(0, process.connection.status.value.waitingChanges)
    }

    @Test
    fun `changes without a connection wait until the next synchronisation`() = runTest {
        val process = unlocked()
        remote.problem = RemoteProblem.UNREACHABLE
        phone.time += 5.minutes
        repeat(2) { process.add("New $it") }
        val offline = SyncState.Failed(SyncProblem.UNREACHABLE)
        assertEquals(synced.copy(state = offline, waitingChanges = 2), process.connection.status.value)
        remote.problem = null
        process.sync.synchronise()
        assertEquals(synced.copy(lastSuccess = phone.time), process.connection.status.value)
    }

    @Test
    fun `a change that cannot be counted is waiting too`() = runTest {
        val process = unlocked()
        remote.problem = RemoteProblem.UNREACHABLE
        // In the same second as the last synchronisation.
        process.add("New")
        assertEquals(1, process.connection.status.value.waitingChanges)
    }

    @Test
    fun `the status stays while the app is locked`() = runTest {
        val process = unlocked()
        process.lock.lock()
        assertEquals(synced, process.connection.status.value)
        process.lock.unlock(passphrase)
        assertEquals(synced, process.connection.status.value)
    }

    @Test
    fun `the last connection is known also without its password`() = runTest {
        val previous = PreviousConnection(TEST_ACCOUNT.serverUrl, TEST_ACCOUNT.loginName, RemotePath.DEFAULT)
        assertEquals(previous, phone.Process().connection.previous())
        phone.syncStore.data = null
        assertNull(phone.Process().connection.previous())
    }

    @Test
    fun `disconnecting revokes the access and leaves the vault on both sides`() = runTest {
        val process = unlocked()
        val file = remote.file
        val onPhone = phone.files.vault
        assertTrue(process.connection.disconnect())
        assertEquals(listOf("revoke app-password"), phone.nextcloud.logins.requests)
        assertNull(phone.credentials.account)
        assertNull(phone.syncStore.data)
        assertNull(process.connection.leftAccess.value)
        assertEquals(SyncStatus(SyncState.NotConnected), process.connection.status.value)
        process.add("New")
        assertContentEquals(file, remote.file)
        assertFalse(onPhone.contentEquals(phone.files.vault))
    }

    @Test
    fun `without the server only the phone is disconnected`() = runTest {
        val process = unlocked()
        phone.nextcloud.logins.canRevoke = false
        assertTrue(process.connection.disconnect())
        assertNull(phone.credentials.account)
        assertEquals(LeftAccess.CONNECTION, process.connection.leftAccess.value)
        process.connection.connected()
        assertNull(process.connection.leftAccess.value)
    }

    @Test
    fun `a server that does not answer cannot keep the phone connected`() = runTest {
        phone.dispatcher = UnconfinedTestDispatcher(testScheduler)
        val process = unlocked()
        phone.nextcloud.logins.duringRequest = { awaitCancellation() }
        assertTrue(process.connection.disconnect())
        assertEquals(15.seconds, testScheduler.currentTime.milliseconds)
        assertNull(phone.credentials.account)
        assertEquals(LeftAccess.CONNECTION, process.connection.leftAccess.value)
    }

    @Test
    fun `the access is left if the password cannot be read any more`() = runTest {
        phone.credentials.isReadable = false
        val process = unlocked()
        assertEquals(SyncState.SignedOut, process.connection.status.value.state)
        assertTrue(process.connection.disconnect())
        assertEquals(LeftAccess.CONNECTION, process.connection.leftAccess.value)
        assertEquals(emptyList(), phone.nextcloud.logins.requests)
    }

    @Test
    fun `disconnecting that failed can be repeated`() = runTest {
        val process = unlocked()
        phone.credentials.fails = true
        assertFalse(process.connection.disconnect())
        assertNotNull(phone.credentials.account)
        assertEquals(SyncState.Idle, process.sync.state.value)
        phone.credentials.fails = false
        phone.syncStore.fails = true
        assertFalse(process.connection.disconnect())
        assertEquals(SyncState.NotConnected, process.sync.state.value)
        phone.syncStore.fails = false
        assertTrue(process.connection.disconnect())
        assertNull(phone.syncStore.data)
    }

    @Test
    fun `removing the vault also revokes the access and leaves the file on the server unchanged`() = runTest {
        val process = unlocked()
        val file = remote.file
        remote.requests.clear()
        process.lock.lock()
        assertTrue(process.lock.remove())
        assertEquals(listOf("revoke app-password"), phone.nextcloud.logins.requests)
        assertNull(phone.credentials.account)
        assertNull(phone.syncStore.data)
        assertFalse(phone.files.exists())
        assertContentEquals(file, remote.file)
        assertEquals(emptyList(), remote.requests)
    }

    @Test
    fun `the status does not show who the user is`() = assertFalse("alice" in synced.toString())
}
