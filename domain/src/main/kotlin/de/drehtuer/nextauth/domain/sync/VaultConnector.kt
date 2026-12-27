package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.nextcloud.ConnectProblem
import de.drehtuer.nextauth.domain.nextcloud.ConnectResult
import de.drehtuer.nextauth.domain.nextcloud.Connector
import de.drehtuer.nextauth.domain.nextcloud.CredentialStore
import de.drehtuer.nextauth.domain.nextcloud.DownloadResult
import de.drehtuer.nextauth.domain.nextcloud.EtagWait
import de.drehtuer.nextauth.domain.nextcloud.FoundVault
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.UploadResult
import de.drehtuer.nextauth.domain.nextcloud.VaultRemote
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.VaultFiles
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** What the phone has stored: its vault, and the connection with Nextcloud. */
class PhoneStorage(
    val files: VaultFiles,
    val vault: VaultStore,
    val opener: VaultOpener,
    val sync: SyncStore,
    val credentials: CredentialStore,
)

/**
 * Connects by the rules of design.md, D18: a file on the server and a vault on the phone are never replaced, only
 * merged. The account is stored last, so that an interruption leaves no connection that is only half set up.
 *
 * @param session the open vault, or null if the app is locked or has none
 */
class VaultConnector(
    private val remotes: (NextcloudAccount, RemotePath) -> VaultRemote,
    private val phone: PhoneStorage,
    private val session: () -> VaultSession?,
    private val now: () -> Instant,
    private val time: TimeSource,
    private val dispatcher: CoroutineDispatcher,
) : Connector {
    /** The file that [open] has stored on the empty phone. */
    @Volatile
    private var storedFile: ByteArray? = null

    override suspend fun check(account: NextcloudAccount, path: RemotePath): ConnectResult = withContext(dispatcher) {
        val remote = remotes(account, path)
        when (val result = remote.download()) {
            is DownloadResult.Downloaded -> found(result)
            is DownloadResult.Failed -> result.problem.toOutcome().toResult()
            DownloadResult.Missing, DownloadResult.Unchanged ->
                if (phone.files.exists()) uploadFirst(remote, account, path) else failed(ConnectProblem.NoVault)
        }
    }

    private suspend fun found(download: DownloadResult.Downloaded): ConnectResult {
        val hash = session()?.currentHash
        val isSame = hash != null && phone.vault.decode(download.file, hash) is DecodeResult.Opened
        val lastChanged = download.age?.let { now() - it }
        return ConnectResult.Found(FoundVault(isPhoneEmpty = !phone.files.exists(), isSame, lastChanged))
    }

    private suspend fun uploadFirst(remote: VaultRemote, account: NextcloudAccount, path: RemotePath): ConnectResult {
        val file = session()?.withFile { it } ?: return failed(null)
        return when (val result = remote.uploadWithFolders(file, replaces = null)) {
            is UploadResult.Uploaded -> store(account, SyncData(path, result.etag, FileDigest.of(file), now()))
            is UploadResult.Failed -> result.problem.toOutcome().toResult()
            // Another device has just created the file.
            UploadResult.Changed, UploadResult.FolderMissing -> when (val download = remote.download()) {
                is DownloadResult.Downloaded -> found(download)
                else -> failed(ConnectProblem.Other(SyncProblem.BUSY))
            }
        }
    }

    override suspend fun useExisting(
        account: NextcloudAccount,
        path: RemotePath,
        hash: PassphraseHash,
    ): ConnectResult = withContext(dispatcher) {
        val remote = remotes(account, path)
        if (phone.files.exists()) merge(remote, account, path, hash) else open(remote, account, path, hash)
    }

    /** One cycle of the synchronisation. What it records is stored only if it succeeds. */
    private suspend fun merge(
        remote: VaultRemote,
        account: NextcloudAccount,
        path: RemotePath,
        hash: PassphraseHash,
    ): ConnectResult {
        val session = session() ?: return failed(null)
        val records = TemporarySyncStore(SyncData(path))
        val request = SyncRequest(passphrase = hash)
        val outcome = SyncCycle(remote, session, request, SyncRecords(records), EtagWait(time), now).run()
        return if (outcome == SyncOutcome.Done) store(account, records.data) else outcome.toResult()
    }

    private suspend fun open(
        remote: VaultRemote,
        account: NextcloudAccount,
        path: RemotePath,
        hash: PassphraseHash,
    ): ConnectResult = when (val download = remote.download()) {
        is DownloadResult.Downloaded -> when (val decoded = phone.vault.decode(download.file, hash)) {
            is DecodeResult.Opened -> {
                val data = SyncData(path, download.etag, FileDigest.of(download.file), now())
                openStored(download.file, decoded, hash, account, data)
            }
            is DecodeResult.Failed -> decoded.problem.toOutcome().toResult()
        }
        is DownloadResult.Failed -> download.problem.toOutcome().toResult()
        DownloadResult.Missing, DownloadResult.Unchanged -> failed(ConnectProblem.NoVault)
    }

    /** Stores the [file] as it is, unless it has an old format. Then the next cycle uploads the new one. */
    private suspend fun openStored(
        file: ByteArray,
        decoded: DecodeResult.Opened,
        hash: PassphraseHash,
        account: NextcloudAccount,
        data: SyncData,
    ): ConnectResult {
        // Not to be cancelled in between, so that it is always known what has to be removed.
        val stored = withContext(NonCancellable) {
            val result = if (decoded.isOldFormat) phone.vault.save(decoded.vault, hash) else phone.vault.save(file)
            storedFile = if (result == StoreResult.STORED) phone.vault.file() else null
            result
        }
        val opened = if (stored == StoreResult.STORED) phone.opener.open(hash) as? OpenResult.Opened else null
        val result = if (opened == null) null else store(account, data)
        if (opened != null && result is ConnectResult.Connected) return ConnectResult.Connected(opened.session)
        removeStoredFile()
        val problem =
            if (stored == StoreResult.STORAGE_FULL) SyncProblem.PHONE_STORAGE_FULL else SyncProblem.PHONE_STORAGE_FAILED
        return failed(ConnectProblem.Other(problem))
    }

    override suspend fun renew(account: NextcloudAccount): ConnectResult = withContext(dispatcher) {
        if (phone.sync.load() != null && phone.credentials.save(account)) ConnectResult.Connected() else STORAGE_FAILED
    }

    override suspend fun forget(account: NextcloudAccount, removesVault: Boolean) = withContext(dispatcher) {
        if (phone.credentials.load() == account) {
            phone.credentials.delete()
            phone.sync.delete()
        }
        if (removesVault) removeStoredFile()
    }

    /** Only if it is still exactly the file that was stored for the connection. */
    private suspend fun removeStoredFile() {
        val file = storedFile
        if (file != null && phone.vault.file().contentEquals(file)) phone.vault.delete()
        storedFile = null
    }

    /** If this fails, an account from before keeps its data. */
    private fun store(account: NextcloudAccount, data: SyncData): ConnectResult {
        val before = phone.sync.load()
        if (phone.sync.save(data) && phone.credentials.save(account)) return ConnectResult.Connected()
        if (before == null) phone.sync.delete() else phone.sync.save(before)
        return STORAGE_FAILED
    }

    private class TemporarySyncStore(var data: SyncData) : SyncStore {
        override fun load() = data

        override fun save(data: SyncData): Boolean {
            this.data = data
            return true
        }

        override fun delete() = true
    }

    private companion object {
        val STORAGE_FAILED = failed(ConnectProblem.Other(SyncProblem.PHONE_STORAGE_FAILED))
    }
}

private fun failed(problem: ConnectProblem?) = ConnectResult.Failed(problem)

private fun SyncOutcome.toResult(): ConnectResult = when (this) {
    is SyncOutcome.Failed -> failed(ConnectProblem.Other(problem))
    is SyncOutcome.PassphraseNeeded -> failed(ConnectProblem.WrongPassphrase)
    SyncOutcome.SignedOut -> failed(ConnectProblem.AccessRejected)
    SyncOutcome.Interrupted, SyncOutcome.RemoteMissing, SyncOutcome.Done -> failed(null)
}
