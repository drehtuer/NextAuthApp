package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.FakeAccessStore
import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.nextcloud.ConnectProblem
import de.drehtuer.nextauth.domain.nextcloud.ConnectResult
import de.drehtuer.nextauth.domain.nextcloud.FakeCredentialStore
import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.nextcloud.FoundVault
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultConnectorTest {
    private val codec = FakeVaultCodec()
    private val remote = FakeVaultRemote()
    private val files = FakeVaultFiles()
    private val syncStore = FakeSyncStore()
    private val credentials = FakeCredentialStore()
    private val path = RemotePath(listOf("Folder"), "vault.kdbx")
    private val hash = PassphraseHash.of("the phone's passphrase")
    private val serverHash = PassphraseHash.of("the server's passphrase")
    private var session: VaultSession? = null

    private fun vault(provider: String): Vault {
        val top = testFolder("NextAuth", parent = null)
        return Vault(listOf(top), listOf(testEntry(provider, top.id)))
    }

    private fun TestScope.connector(): VaultConnector {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = VaultStore(codec, files, dispatcher)
        val opener = VaultOpener(store, VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys()), SyncRecords(syncStore))
        val phone = PhoneStorage(files, store, opener, syncStore, credentials)
        return VaultConnector({ account, path ->
            assertEquals(TEST_ACCOUNT, account)
            assertEquals(this@VaultConnectorTest.path, path)
            remote
        }, phone, { session }, { TEST_TIME }, testTimeSource, dispatcher)
    }

    /** The phone has an open vault with the entry "Phone". */
    private suspend fun TestScope.openPhone() {
        files.vault = codec.encode(vault("Phone"), hash)
        val store = VaultStore(codec, files, StandardTestDispatcher(testScheduler))
        val opener = VaultOpener(store, VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys()), SyncRecords(syncStore))
        session = (opener.open(hash) as OpenResult.Opened).session
    }

    private fun failed(problem: SyncProblem) = ConnectResult.Failed(ConnectProblem.Other(problem))

    private fun providers(file: ByteArray?, hash: PassphraseHash) =
        assertIs<DecodeResult.Opened>(codec.decode(checkNotNull(file), hash)).vault.providers()

    private fun assertNothingStored() {
        assertNull(syncStore.data)
        assertNull(credentials.account)
    }

    @Test
    fun `without a file on the server the vault is uploaded`() = runTest {
        openPhone()
        remote.hasFolder = false
        assertEquals(ConnectResult.Connected(), connector().check(TEST_ACCOUNT, path))
        assertContentEquals(files.vault, remote.file)
        assertEquals(TEST_ACCOUNT, credentials.account)
        val digest = FileDigest.of(checkNotNull(files.vault))
        assertEquals(SyncData(path, remote.etag, digest, TEST_TIME), syncStore.data)
    }

    @Test
    fun `without a vault on either side there is nothing to connect`() = runTest {
        assertEquals(ConnectResult.Failed(ConnectProblem.NoVault), connector().check(TEST_ACCOUNT, path))
        val result = connector().useExisting(TEST_ACCOUNT, path, hash)
        assertEquals(ConnectResult.Failed(ConnectProblem.NoVault), result)
        assertNothingStored()
    }

    @Test
    fun `an existing file is only reported`() = runTest {
        remote.put(codec.encode(vault("Server"), serverHash))
        val file = remote.file
        val connector = connector()
        assertEquals(ConnectResult.Found(FoundVault(true, false)), connector.check(TEST_ACCOUNT, path))
        openPhone()
        val onPhone = files.vault
        assertEquals(ConnectResult.Found(FoundVault(false, false)), connector.check(TEST_ACCOUNT, path))
        remote.put(codec.encode(vault("Server"), hash))
        remote.age = 2.hours
        val found = FoundVault(isPhoneEmpty = false, hasSamePassphrase = true, TEST_TIME - 2.hours)
        assertEquals(ConnectResult.Found(found), connector.check(TEST_ACCOUNT, path))
        remote.put(file)
        remote.requests.clear()
        connector.check(TEST_ACCOUNT, path)
        assertEquals(listOf("download"), remote.requests)
        assertContentEquals(file, remote.file)
        assertContentEquals(onPhone, files.vault)
        assertNothingStored()
    }

    @Test
    fun `a file that appears during the check is not replaced`() = runTest {
        openPhone()
        val file = codec.encode(vault("Server"), serverHash)
        remote.beforeRequest = { if (it == "upload") remote.put(file) }
        assertEquals(ConnectResult.Found(FoundVault(false, false)), connector().check(TEST_ACCOUNT, path))
        assertContentEquals(file, remote.file)
        remote.put(null)
        remote.beforeRequest = {
            remote.put(if (it == "upload") file else null)
        }
        assertEquals(failed(SyncProblem.BUSY), connector().check(TEST_ACCOUNT, path))
        assertNothingStored()
    }

    @Test
    fun `an empty phone opens the server's vault`() = runTest {
        remote.put(codec.encode(vault("Server"), serverHash))
        val connector = connector()
        val wrong = connector.useExisting(TEST_ACCOUNT, path, hash)
        assertEquals(ConnectResult.Failed(ConnectProblem.WrongPassphrase), wrong)
        assertNull(files.vault)
        assertNothingStored()
        val result = assertIs<ConnectResult.Connected>(connector.useExisting(TEST_ACCOUNT, path, serverHash))
        assertEquals(setOf("Server"), result.openedVault?.vault?.value?.providers())
        assertContentEquals(remote.file, files.vault)
        assertEquals(TEST_ACCOUNT, credentials.account)
        val digest = FileDigest.of(checkNotNull(remote.file))
        assertEquals(SyncData(path, remote.etag, digest, TEST_TIME), syncStore.data)
        assertEquals(listOf("download", "download"), remote.requests)
    }

    @Test
    fun `an empty phone stores an old format of the server in the current one`() = runTest {
        val old = codec.encodeOld(vault("Server"), serverHash)
        remote.put(old)
        val connector = connector()
        val result = assertIs<ConnectResult.Connected>(connector.useExisting(TEST_ACCOUNT, path, serverHash))
        assertEquals(setOf("Server"), result.openedVault?.vault?.value?.providers())
        val stored = codec.decode(checkNotNull(files.vault), serverHash)
        assertFalse(assertIs<DecodeResult.Opened>(stored).isOldFormat)
        // The next cycle uploads it, because only the old file is known as synchronised.
        assertContentEquals(old, remote.file)
        assertEquals(FileDigest.of(old), syncStore.data?.digest)
        connector.forget(TEST_ACCOUNT, removesVault = true)
        assertNull(files.vault)
    }

    @Test
    fun `merging keeps the entries of both and takes the passphrase of the server`() = runTest {
        openPhone()
        remote.put(codec.encode(vault("Server"), serverHash))
        val connector = connector()
        val wrong = connector.useExisting(TEST_ACCOUNT, path, PassphraseHash.of("wrong"))
        assertEquals(ConnectResult.Failed(ConnectProblem.WrongPassphrase), wrong)
        assertEquals(setOf("Phone"), providers(files.vault, hash))
        assertNothingStored()
        assertEquals(ConnectResult.Connected(), connector.useExisting(TEST_ACCOUNT, path, serverHash))
        for (file in listOf(files.vault, remote.file)) {
            assertEquals(setOf("Phone", "Server"), providers(file, serverHash))
        }
        assertEquals(serverHash, session?.currentHash)
        assertEquals(TEST_ACCOUNT, credentials.account)
        assertEquals(FileDigest.of(checkNotNull(remote.file)), syncStore.data?.digest)
        assertEquals(path, syncStore.data?.path)
    }

    @Test
    fun `while the app is locked nothing happens`() = runTest {
        openPhone()
        session = null
        assertEquals(ConnectResult.Failed(null), connector().check(TEST_ACCOUNT, path))
        remote.put(codec.encode(vault("Server"), serverHash))
        assertEquals(ConnectResult.Failed(null), connector().useExisting(TEST_ACCOUNT, path, serverHash))
        assertNothingStored()
        openPhone()
        remote.beforeRequest = { session?.lock() }
        assertEquals(ConnectResult.Failed(null), connector().useExisting(TEST_ACCOUNT, path, serverHash))
        assertNothingStored()
    }

    @Test
    fun `problems of the server are named`() = runTest {
        val problems = mapOf(
            RemoteProblem.UNREACHABLE to failed(SyncProblem.UNREACHABLE),
            RemoteProblem.LOCKED to failed(SyncProblem.BUSY),
            RemoteProblem.ACCESS_REJECTED to ConnectResult.Failed(ConnectProblem.AccessRejected),
        )
        for ((problem, expected) in problems) {
            remote.beforeRequest = {}
            remote.problem = problem
            files.vault = null
            assertEquals(expected, connector().check(TEST_ACCOUNT, path))
            assertEquals(expected, connector().useExisting(TEST_ACCOUNT, path, hash))
            openPhone()
            assertEquals(expected, connector().useExisting(TEST_ACCOUNT, path, hash))
            remote.beforeRequest = { remote.problem = problem.takeIf { _ -> it == "upload" } }
            assertEquals(expected, connector().check(TEST_ACCOUNT, path))
        }
        assertNothingStored()
    }

    @Test
    fun `if the phone cannot store everything, it stays as it was`() = runTest {
        remote.put(codec.encode(vault("Server"), serverHash))
        for ((failure, problem) in listOf(
            StoreResult.STORAGE_FULL to SyncProblem.PHONE_STORAGE_FULL,
            StoreResult.FAILED to SyncProblem.PHONE_STORAGE_FAILED,
        )) {
            files.failure = failure
            assertEquals(failed(problem), connector().useExisting(TEST_ACCOUNT, path, serverHash))
        }
        files.failure = null
        credentials.fails = true
        val result = connector().useExisting(TEST_ACCOUNT, path, serverHash)
        assertEquals(failed(SyncProblem.PHONE_STORAGE_FAILED), result)
        assertNull(files.vault)
        syncStore.fails = true
        connector().useExisting(TEST_ACCOUNT, path, serverHash)
        assertNull(files.vault)
        openPhone()
        remote.put(null)
        assertEquals(failed(SyncProblem.PHONE_STORAGE_FAILED), connector().check(TEST_ACCOUNT, path))
        assertEquals(setOf("Phone"), providers(files.vault, hash))
    }

    @Test
    fun `a failed switch to another account keeps the data of the one before`() = runTest {
        openPhone()
        val before = SyncData(RemotePath.DEFAULT, "etag", FileDigest("digest"), TEST_TIME)
        syncStore.data = before
        credentials.account = TEST_ACCOUNT.copy(loginName = "bob")
        credentials.fails = true
        assertEquals(failed(SyncProblem.PHONE_STORAGE_FAILED), connector().check(TEST_ACCOUNT, path))
        assertEquals(before, syncStore.data)
        assertEquals("bob", credentials.account?.loginName)
    }

    @Test
    fun `signing in again changes only the app password`() = runTest {
        assertEquals(failed(SyncProblem.PHONE_STORAGE_FAILED), connector().renew(TEST_ACCOUNT))
        val data = SyncData(path, "etag", FileDigest("digest"), TEST_TIME)
        syncStore.data = data
        credentials.account = TEST_ACCOUNT.copy(appPassword = "old")
        credentials.fails = true
        assertEquals(failed(SyncProblem.PHONE_STORAGE_FAILED), connector().renew(TEST_ACCOUNT))
        credentials.fails = false
        assertEquals(ConnectResult.Connected(), connector().renew(TEST_ACCOUNT))
        assertEquals(TEST_ACCOUNT, credentials.account)
        assertEquals(data, syncStore.data)
        assertEquals(emptyList(), remote.requests)
    }

    @Test
    fun `cancelling takes back only what was stored for this connection`() = runTest {
        remote.put(codec.encode(vault("Server"), serverHash))
        val connector = connector()
        connector.useExisting(TEST_ACCOUNT, path, serverHash)
        connector.forget(TEST_ACCOUNT, removesVault = true)
        assertNull(files.vault)
        assertNothingStored()

        connector.useExisting(TEST_ACCOUNT, path, serverHash)
        connector.forget(TEST_ACCOUNT, removesVault = false)
        assertContentEquals(remote.file, files.vault)
        files.vault = codec.encode(vault("Changed"), serverHash)
        connector.forget(TEST_ACCOUNT, removesVault = true)
        assertEquals(setOf("Changed"), providers(files.vault, serverHash))

        openPhone()
        val other = TEST_ACCOUNT.copy(appPassword = "old")
        credentials.account = other
        syncStore.data = SyncData(path)
        connector().forget(TEST_ACCOUNT, removesVault = true)
        assertEquals(other, credentials.account)
        assertEquals(SyncData(path), syncStore.data)
        assertEquals(setOf("Phone"), providers(files.vault, hash))
    }
}
