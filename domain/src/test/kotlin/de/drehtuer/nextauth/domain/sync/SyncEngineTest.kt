package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testFolder
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncEngineTest {
    private val codec = FakeVaultCodec()
    private val remote = FakeVaultRemote()
    private val hash = PassphraseHash.of("the passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")
    private val vault = Vault(listOf(testFolder("NextAuth", parent = null)), emptyList())

    private suspend fun TestScope.device(remote: FakeVaultRemote = this@SyncEngineTest.remote) =
        SyncTestDevice(this, codec, remote, hash).also { it.create(vault) }

    /** Two phones that have synchronised the same vault. */
    private suspend fun TestScope.twoDevices(remote: FakeVaultRemote = this@SyncEngineTest.remote) =
        List(2) { device(remote) }.onEach { assertEquals(SyncOutcome.Done, it.sync()) }.also { remote.requests.clear() }

    private fun onServer(hash: PassphraseHash = this.hash) =
        (codec.decode(checkNotNull(remote.file), hash) as DecodeResult.Opened).vault.providers()

    @Test
    fun `the first synchronisation creates the folder and the file`() = runTest {
        remote.hasFolder = false
        val phone = device()
        assertTrue(phone.hasUnsentChanges())
        assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(listOf("download", "upload", "folders", "upload"), remote.requests)
        assertContentEquals(phone.files.vault, remote.file)
        val data = checkNotNull(phone.syncStore.data)
        assertEquals(remote.etag, data.etag)
        assertEquals(FileDigest.of(checkNotNull(remote.file)), data.digest)
        assertEquals(TEST_TIME, data.lastSuccess)
        assertFalse(phone.hasUnsentChanges())
    }

    @Test
    fun `without changes nothing is transferred`() = runTest {
        val (phone) = twoDevices()
        assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(listOf("download"), remote.requests)
    }

    @Test
    fun `a change on the phone is uploaded`() = runTest {
        val (phone) = twoDevices()
        phone.add("New")
        assertTrue(phone.hasUnsentChanges())
        assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(setOf("New"), onServer())
        assertEquals(listOf("download", "upload"), remote.requests)
    }

    @Test
    fun `a change on the server replaces the file on the phone without an upload`() = runTest {
        val (a, b) = twoDevices()
        a.add("New")
        a.sync()
        remote.requests.clear()
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("New"), b.providers())
        assertContentEquals(remote.file, b.files.vault)
        assertEquals(listOf("download"), remote.requests)
        assertFalse(b.hasUnsentChanges())
    }

    @Test
    fun `a file in an old format is replaced on both sides`() = runTest {
        val (a, b) = twoDevices()
        a.add("New")
        remote.put(codec.encodeOld(checkNotNull(a.session.vault.value), hash))
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("New"), b.providers())
        assertEquals(listOf("download", "upload"), remote.requests)
        assertContentEquals(remote.file, b.files.vault)
        val stored = codec.decode(checkNotNull(remote.file), hash) as DecodeResult.Opened
        assertFalse(stored.isOldFormat)
        assertFalse(b.hasUnsentChanges())
    }

    @Test
    fun `an old version that is put back on the server is replaced again`() = runTest {
        val (a, b) = twoDevices()
        val old = remote.file
        a.add("New")
        a.sync()
        b.sync()
        remote.put(old)
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("New"), b.providers())
        assertEquals(setOf("New"), onServer())
        remote.requests.clear()
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(listOf("download"), remote.requests)
        assertContentEquals(remote.file, a.files.vault)
    }

    @Test
    fun `changes made offline on two phones are on both afterwards`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        b.add("From B")
        for (phone in listOf(a, b, a)) assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(setOf("From A", "From B"), onServer())
        assertEquals(onServer(), a.providers())
        assertEquals(onServer(), b.providers())
        remote.requests.clear()
        for (phone in listOf(b, a)) phone.sync()
        assertEquals(listOf("download", "download"), remote.requests)
    }

    @Test
    fun `the same content in another file is not uploaded`() = runTest {
        val (a, b) = twoDevices()
        a.add("New")
        a.sync()
        val other = codec.encode(checkNotNull(a.session.vault.value), hash)
        b.sync()
        b.session.change { it.copy(folders = it.folders.map { folder -> folder.copy(name = "Changed") }) }
        b.session.change { it.copy(folders = it.folders.map { folder -> folder.copy(name = "NextAuth") }) }
        remote.put(other)
        remote.requests.clear()
        assertEquals(SyncOutcome.Done, b.sync())
        assertContentEquals(other, b.files.vault)
        assertEquals(listOf("download"), remote.requests)
    }

    @Test
    fun `a version that appears before the upload is merged first`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        b.add("From B")
        remote.beforeRequest = {
            if (it == "upload") {
                remote.beforeRequest = {}
                assertEquals(SyncOutcome.Done, b.sync())
            }
        }
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(setOf("From A", "From B"), onServer())
    }

    @Test
    fun `after three attempts the changes wait on the phone`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        var number = 0
        remote.beforeRequest = {
            if (it == "upload") {
                b.session.change { vault -> vault.copy(folders = vault.folders.map { f -> f.copy(name = "$number") }) }
                remote.put(codec.encode(checkNotNull(b.session.vault.value), hash))
                number++
            }
        }
        assertEquals(SyncOutcome.Failed(SyncProblem.BUSY), a.sync())
        assertEquals(3, number)
        assertTrue(a.hasUnsentChanges())
        remote.beforeRequest = {}
        assertEquals(SyncOutcome.Done, a.sync())
        assertEquals(setOf("From A"), onServer())
    }

    @Test
    fun `while the file is locked the app waits briefly`() = runTest {
        val (phone) = twoDevices()
        phone.add("New")
        remote.problem = RemoteProblem.LOCKED
        remote.beforeRequest = { if (remote.requests.size == 3) remote.problem = null }
        val start = currentTime
        assertEquals(SyncOutcome.Done, phone.sync())
        assertTrue(currentTime - start in 2000..8000)
        remote.beforeRequest = { name -> remote.problem = RemoteProblem.LOCKED.takeIf { name == "upload" } }
        phone.add("Another")
        assertEquals(SyncOutcome.Failed(SyncProblem.BUSY), phone.sync())
        assertTrue(phone.hasUnsentChanges())
    }

    @Test
    fun `an edit during the download is merged and uploaded`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        a.sync()
        remote.beforeRequest = {
            remote.beforeRequest = {}
            b.add("Meanwhile")
        }
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("From A", "Meanwhile"), b.providers())
        assertEquals(b.providers(), onServer())
    }

    @Test
    fun `an edit during the upload is not on the server yet`() = runTest {
        val (phone) = twoDevices()
        phone.add("First")
        remote.beforeRequest = { if (it == "upload") phone.add("Meanwhile") }
        assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(setOf("First"), onServer())
        assertTrue(phone.hasUnsentChanges())
        remote.beforeRequest = {}
        phone.sync()
        assertEquals(setOf("First", "Meanwhile"), onServer())
    }

    @Test
    fun `without the ETag of the upload the next cycle finds it out`() = runTest {
        remote.tellsEtag = false
        val phone = device()
        phone.sync()
        assertNull(phone.syncStore.data?.etag)
        phone.add("New")
        assertEquals(SyncOutcome.Done, phone.sync())
        assertEquals(setOf("New"), onServer())
        phone.sync()
        assertEquals(remote.etag, phone.syncStore.data?.etag)
    }

    @Test
    fun `no version gets the ETag of the one before`() = runTest {
        val slow = FakeVaultRemote { "\"second ${currentTime / 1000}\"" }
        val (a, b) = twoDevices(slow)
        repeat(3) {
            a.add("From A $it")
            assertEquals(SyncOutcome.Done, a.sync())
            b.add("From B $it")
            assertEquals(SyncOutcome.Done, b.sync())
        }
        a.sync()
        assertEquals(6, a.providers().size)
        assertEquals(a.providers(), b.providers())
    }

    @Test
    fun `a missing file is uploaded again only if the user wants it`() = runTest {
        val (phone) = twoDevices()
        remote.put(null)
        remote.hasFolder = false
        assertEquals(SyncOutcome.RemoteMissing, phone.sync())
        assertNull(remote.file)
        assertEquals(SyncOutcome.Done, phone.sync(SyncRequest(uploadAgain = true)))
        assertContentEquals(phone.files.vault, remote.file)
        remote.put(null)
        phone.add("New")
        assertEquals(SyncOutcome.RemoteMissing, phone.sync())
    }

    @Test
    fun `a file that cannot be opened changes nothing`() = runTest {
        val (phone) = twoDevices()
        phone.add("New")
        val before = phone.files.vault
        for ((file, problem) in listOf(
            "FAKE 0" to SyncProblem.DAMAGED_FILE,
            "something else" to SyncProblem.NOT_A_VAULT,
        )) {
            remote.put(file.encodeToByteArray())
            assertEquals(SyncOutcome.Failed(problem), phone.sync())
            assertContentEquals(file.encodeToByteArray(), remote.file)
        }
        assertContentEquals(before, phone.files.vault)
    }

    @Test
    fun `a passphrase from another device is asked for and then used on this phone`() = runTest {
        val (phone) = twoDevices()
        phone.add("From here")
        remote.put(codec.encode(vault, newHash))
        assertEquals(SyncOutcome.PassphraseNeeded(rejected = false), phone.sync())
        val wrong = SyncRequest(passphrase = PassphraseHash.of("wrong"))
        assertEquals(SyncOutcome.PassphraseNeeded(rejected = true), phone.sync(wrong))
        assertEquals(setOf("From here"), phone.providers())
        assertEquals(SyncOutcome.Done, phone.sync(SyncRequest(passphrase = newHash)))
        assertEquals(setOf("From here"), onServer(newHash))
        phone.hash = newHash
        phone.open()
        assertEquals(setOf("From here"), phone.providers())
    }

    @Test
    fun `problems of the server are named and change nothing`() = runTest {
        val (phone) = twoDevices()
        phone.add("New")
        val before = remote.file
        for ((problem, outcome) in mapOf(
            RemoteProblem.UNREACHABLE to SyncOutcome.Failed(SyncProblem.UNREACHABLE),
            RemoteProblem.UNTRUSTED_CERTIFICATE to SyncOutcome.Failed(SyncProblem.UNTRUSTED_CERTIFICATE),
            RemoteProblem.ACCESS_REJECTED to SyncOutcome.SignedOut,
            RemoteProblem.STORAGE_FULL to SyncOutcome.Failed(SyncProblem.SERVER_STORAGE_FULL),
            RemoteProblem.NOT_A_VAULT to SyncOutcome.Failed(SyncProblem.NOT_A_VAULT),
            RemoteProblem.SERVER_ERROR to SyncOutcome.Failed(SyncProblem.SERVER_ERROR),
        )) {
            for (request in listOf("download", "upload")) {
                remote.beforeRequest = { remote.problem = problem.takeIf { _ -> it == request } }
                assertEquals(outcome, phone.sync())
            }
        }
        assertContentEquals(before, remote.file)
        assertTrue(phone.hasUnsentChanges())
    }

    @Test
    fun `a folder that cannot be created is reported`() = runTest {
        remote.hasFolder = false
        remote.beforeRequest = { remote.problem = RemoteProblem.STORAGE_FULL.takeIf { _ -> it == "folders" } }
        assertEquals(SyncOutcome.Failed(SyncProblem.SERVER_STORAGE_FULL), device().sync())
        remote.problem = null
        remote.beforeRequest = { if (it == "upload") remote.hasFolder = false }
        assertEquals(SyncOutcome.Failed(SyncProblem.NOT_A_VAULT), device().sync())
    }

    @Test
    fun `without an account the app is signed out`() = runTest {
        val phone = device()
        phone.isSignedIn = false
        assertEquals(SyncOutcome.SignedOut, phone.sync())
        phone.isSignedIn = true
        phone.syncStore.data = null
        assertEquals(SyncOutcome.SignedOut, phone.sync())
        assertFalse(phone.hasUnsentChanges())
        assertEquals(emptyList(), remote.requests)
    }

    @Test
    fun `problems of the phone's storage lose nothing`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        a.sync()
        b.files.failure = StoreResult.STORAGE_FULL
        assertEquals(SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FULL), b.sync())
        b.files.failure = StoreResult.FAILED
        assertEquals(SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED), b.sync())
        b.files.failure = null
        b.syncStore.fails = true
        assertEquals(SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED), b.sync())
        b.add("From B")
        assertEquals(SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED), b.sync())
        b.syncStore.fails = false
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("From A", "From B"), onServer())
        b.files.vault = null
        assertEquals(SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED), b.sync())
    }

    @Test
    fun `locking ends the cycle`() = runTest {
        val (a, b) = twoDevices()
        a.add("From A")
        a.sync()
        remote.beforeRequest = { b.session.lock() }
        assertEquals(SyncOutcome.Interrupted, b.sync())
        assertEquals(SyncOutcome.Interrupted, b.sync())
        b.open()
        remote.beforeRequest = {}
        assertEquals(SyncOutcome.Done, b.sync())
        assertEquals(setOf("From A"), b.providers())
    }

    @Test
    fun `an upload that is running is finished and recorded when the cycle is stopped`() = runTest {
        val (phone) = twoDevices()
        phone.add("New")
        lateinit var stop: () -> Unit
        remote.beforeRequest = { if (it == "upload") stop() }
        val cycle = launch { phone.sync() }
        stop = { cycle.cancel() }
        cycle.join()
        assertTrue(cycle.isCancelled)
        assertEquals(setOf("New"), onServer())
        assertFalse(phone.hasUnsentChanges())

        phone.add("Another")
        remote.requests.clear()
        val early = launch { phone.sync() }
        remote.beforeRequest = { stop() }
        stop = { early.cancel() }
        early.cancelAndJoin()
        assertFalse("upload" in remote.requests)
    }

    @Test
    fun `an older copy that was restored does not replace the newer version on the server`() = runTest {
        val (phone) = twoDevices()
        phone.add("First")
        phone.add("Second")
        phone.sync()
        for (editFirst in listOf(false, true)) {
            phone.files.vault = "FAKE 0".encodeToByteArray()
            phone.open()
            assertEquals(setOf("First"), phone.providers() - "Later")
            if (editFirst) phone.add("Later")
            assertEquals(SyncOutcome.Done, phone.sync())
            assertTrue(onServer().containsAll(listOf("First", "Second")))
            assertEquals(onServer(), phone.providers())
            phone.files.previous = codec.encode(
                checkNotNull(phone.session.vault.value).let { v ->
                    v.copy(entries = v.entries.filter { it.content.provider == "First" })
                },
                hash,
            )
        }
        assertEquals(setOf("First", "Second", "Later"), onServer())
    }
}
