package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.DownloadResult
import de.drehtuer.nextauth.domain.nextcloud.EtagWait
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.UploadResult
import de.drehtuer.nextauth.domain.nextcloud.VaultRemote
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.ReceivedVault
import de.drehtuer.nextauth.domain.vault.VaultSession
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** One cycle of the synchronisation. An interruption between any two steps only leads to another merge later. */
internal class SyncCycle(
    private val remote: VaultRemote,
    private val session: VaultSession,
    private val request: SyncRequest,
    private val records: SyncRecords,
    private val etagWait: EtagWait,
    private val now: () -> Instant,
) {
    /** The vault on this phone and what is stored about the last synchronised one, both of the same moment. */
    private class Local(val file: ByteArray, val data: SyncData) {
        val digest = FileDigest.of(file)
    }

    /** Every step returns the outcome if the cycle ends there, or null if it goes on or has to start again. */
    suspend fun run(): SyncOutcome {
        repeat(MAX_ATTEMPTS) {
            attempt()?.let { outcome -> return outcome }
        }
        return SyncOutcome.Failed(SyncProblem.BUSY)
    }

    private suspend fun attempt(): SyncOutcome? {
        val local = readLocal() ?: return unreadable()
        val data = local.data
        return when (val result = remote.download(data.etag)) {
            DownloadResult.Unchanged -> uploadChanges(data.etag, data.digest)
            DownloadResult.Missing -> {
                val isExpected = data.lastSuccess == null || request.uploadAgain
                if (isExpected) upload(local, replaces = null) else SyncOutcome.RemoteMissing
            }
            is DownloadResult.Downloaded -> {
                etagWait.seen(result.etag, result.age)
                val digest = FileDigest.of(result.file)
                val isNew = digest != data.digest && digest != local.digest
                val outcome = if (isNew) receive(result.file, data) else null
                outcome ?: uploadChanges(result.etag, digest)
            }
            is DownloadResult.Failed -> result.problem.handle()
        }
    }

    private suspend fun receive(file: ByteArray, data: SyncData): SyncOutcome? {
        val hash = session.currentHash ?: return SyncOutcome.Interrupted
        // The previous ones come first, so that an old version on the server never brings back its passphrase.
        val known = listOf(hash) + data.previousHashes(hash)
        for (candidate in (known + listOfNotNull(request.passphrase)).distinct()) {
            when (val result = session.decode(file, candidate)) {
                is DecodeResult.Opened -> {
                    val isNewPassphrase = candidate !in known
                    val received = ReceivedVault(file, result.vault, candidate, isNewPassphrase, result.isOldFormat)
                    return session.receive(received).toOutcome()
                }
                is DecodeResult.Failed ->
                    if (result.problem != DecodeProblem.WRONG_PASSPHRASE) return result.problem.toOutcome()
            }
        }
        return SyncOutcome.PassphraseNeeded(rejected = request.passphrase != null)
    }

    /** Uploads the vault unless it is the version with [digest], which the server has as [etag]. */
    private suspend fun uploadChanges(etag: String?, digest: FileDigest?): SyncOutcome? {
        val local = readLocal() ?: return unreadable()
        return if (local.digest == digest) record(etag, local) else upload(local, etag)
    }

    private suspend fun upload(local: Local, replaces: String?): SyncOutcome? {
        val outcome = withContext(NonCancellable) {
            if (replaces != null) delay(etagWait.remaining(replaces))
            when (val result = remote.uploadWithFolders(local.file, replaces)) {
                is UploadResult.Uploaded -> {
                    result.etag?.let { etagWait.seen(it, age = null) }
                    record(result.etag, local)
                }
                else -> result
            }
        }
        return when (outcome) {
            is SyncOutcome -> outcome
            is UploadResult.Failed -> outcome.problem.handle()
            // Another device was faster.
            else -> null
        }
    }

    private fun record(etag: String?, synchronised: Local): SyncOutcome {
        val isRecorded = records.update {
            it.copy(
                etag = etag,
                digest = synchronised.digest,
                lastSuccess = now(),
                // The others are not needed any more, except to recognise an old version that somebody puts back.
                previousHashes = it.previousHashes.takeLast(KEPT_HASHES),
            )
        }
        return if (isRecorded) SyncOutcome.Done else SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED)
    }

    /** Null if the vault is locked, a file cannot be read, or the user has disconnected. */
    private suspend fun readLocal(): Local? = session.withFile { file -> records.load()?.let { Local(file, it) } }

    private fun unreadable() = if (session.currentHash ==
        null
    ) {
        SyncOutcome.Interrupted
    } else {
        SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED)
    }

    private suspend fun RemoteProblem.handle(): SyncOutcome? = when (this) {
        RemoteProblem.LOCKED -> {
            delay(LOCK_WAIT)
            null
        }
        else -> toOutcome()
    }

    private companion object {
        const val MAX_ATTEMPTS = 3

        /** Each of them costs a second whenever the passphrase was changed on another device. */
        const val KEPT_HASHES = 3
        val LOCK_WAIT = 2.seconds
    }
}

/** Like an upload, but creates the folders of the path if they are missing. */
internal suspend fun VaultRemote.uploadWithFolders(file: ByteArray, replaces: String?): UploadResult {
    val result = upload(file, replaces)
    if (result != UploadResult.FolderMissing || replaces != null) return result
    val problem = createFolders()
    val second = if (problem == null) upload(file, replaces) else UploadResult.Failed(problem)
    return if (second == UploadResult.FolderMissing) UploadResult.Failed(RemoteProblem.NOT_A_VAULT) else second
}

internal fun RemoteProblem.toOutcome(): SyncOutcome = when (this) {
    RemoteProblem.LOCKED -> SyncOutcome.Failed(SyncProblem.BUSY)
    RemoteProblem.ACCESS_REJECTED -> SyncOutcome.SignedOut
    RemoteProblem.UNREACHABLE -> SyncOutcome.Failed(SyncProblem.UNREACHABLE)
    RemoteProblem.UNTRUSTED_CERTIFICATE -> SyncOutcome.Failed(SyncProblem.UNTRUSTED_CERTIFICATE)
    RemoteProblem.STORAGE_FULL -> SyncOutcome.Failed(SyncProblem.SERVER_STORAGE_FULL)
    RemoteProblem.NOT_A_VAULT -> SyncOutcome.Failed(SyncProblem.NOT_A_VAULT)
    RemoteProblem.SERVER_ERROR -> SyncOutcome.Failed(SyncProblem.SERVER_ERROR)
}

internal fun DecodeProblem.toOutcome(): SyncOutcome = when (this) {
    DecodeProblem.WRONG_PASSPHRASE -> SyncOutcome.PassphraseNeeded(rejected = false)
    DecodeProblem.UNKNOWN_FORMAT -> SyncOutcome.Failed(SyncProblem.NOT_A_VAULT)
    DecodeProblem.DAMAGED -> SyncOutcome.Failed(SyncProblem.DAMAGED_FILE)
    DecodeProblem.TOO_MUCH_MEMORY -> SyncOutcome.Failed(SyncProblem.TOO_MUCH_MEMORY)
    DecodeProblem.TOO_SLOW -> SyncOutcome.Failed(SyncProblem.TOO_SLOW)
}

private fun ChangeResult.toOutcome(): SyncOutcome? = when (this) {
    ChangeResult.SAVED -> null
    ChangeResult.LOCKED -> SyncOutcome.Interrupted
    ChangeResult.STORAGE_FULL -> SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FULL)
    ChangeResult.FAILED, ChangeResult.WRONG_PASSPHRASE, ChangeResult.USED_BEFORE ->
        SyncOutcome.Failed(SyncProblem.PHONE_STORAGE_FAILED)
}
