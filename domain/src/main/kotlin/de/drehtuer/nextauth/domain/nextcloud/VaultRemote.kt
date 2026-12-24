package de.drehtuer.nextauth.domain.nextcloud

import kotlin.time.Duration

/** The one vault file on the server, at the path the user has chosen. */
interface VaultRemote {
    /** The file, unless it still is the version [knownEtag]. */
    suspend fun download(knownEtag: String? = null): DownloadResult

    /**
     * Stores [file] on the server, but only if the version there is still the one with the ETag [replaces], or if there
     * is no file in case it is null.
     */
    suspend fun upload(file: ByteArray, replaces: String?): UploadResult

    /** Creates the folders of the path that do not exist yet. Returns why this failed, or null. */
    suspend fun createFolders(): RemoteProblem?
}

sealed interface DownloadResult {
    /** The [age] of the version when the server answered is null if the server did not say it. */
    class Downloaded(val file: ByteArray, val etag: String, val age: Duration?) : DownloadResult

    data object Unchanged : DownloadResult

    data object Missing : DownloadResult

    data class Failed(val problem: RemoteProblem) : DownloadResult
}

sealed interface UploadResult {
    /** The [etag] is null if the server did not send it. It must not be asked for, because it can be a later one. */
    data class Uploaded(val etag: String?) : UploadResult

    /** The file is another version than expected, or is gone. Nothing was stored. */
    data object Changed : UploadResult

    data object FolderMissing : UploadResult

    data class Failed(val problem: RemoteProblem) : UploadResult
}

enum class RemoteProblem {
    UNREACHABLE,
    UNTRUSTED_CERTIFICATE,

    /** The server does not accept the app password, for example because the user has revoked it. */
    ACCESS_REJECTED,

    /** Another upload is running. */
    LOCKED,
    STORAGE_FULL,

    /** There is a folder at the path, or a file that is far too large for a vault. */
    NOT_A_VAULT,
    SERVER_ERROR,
}
