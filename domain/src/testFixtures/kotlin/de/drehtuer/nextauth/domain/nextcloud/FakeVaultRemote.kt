package de.drehtuer.nextauth.domain.nextcloud

import kotlin.time.Duration

/** A server in memory. The [newEtag] of each version is by default a number that is never used again. */
class FakeVaultRemote(private val newEtag: (version: Int) -> String = { "\"$it\"" }) : VaultRemote {
    private var version = 0

    /** The file, which other devices change by [put]. */
    var file: ByteArray? = null
        private set
    var etag: String? = null
        private set
    var hasFolder = true

    /** While this is set, every request fails with it. */
    var problem: RemoteProblem? = null

    /** Whether an upload is answered with the new ETag. */
    var tellsEtag = true

    /** What the server says about the age of each version. */
    var age: Duration? = null
    val requests = mutableListOf<String>()

    /** Runs before a request takes effect, with its name. */
    var beforeRequest: suspend (String) -> Unit = {}

    /** Runs after a request has taken effect. */
    var afterRequest: () -> Unit = {}

    fun put(file: ByteArray?) {
        this.file = file
        etag = file?.let { newEtag(++version) }
    }

    override suspend fun download(knownEtag: String?): DownloadResult = answer("download", DownloadResult::Failed) {
        val (file, etag) = file to etag
        when {
            file == null || etag == null -> DownloadResult.Missing
            etag == knownEtag -> DownloadResult.Unchanged
            else -> DownloadResult.Downloaded(file, etag, age)
        }
    }

    override suspend fun upload(file: ByteArray, replaces: String?): UploadResult =
        answer("upload", UploadResult::Failed) {
            when {
                !hasFolder -> UploadResult.FolderMissing
                etag != replaces -> UploadResult.Changed
                else -> {
                    put(file)
                    UploadResult.Uploaded(etag.takeIf { tellsEtag })
                }
            }
        }

    override suspend fun createFolders(): RemoteProblem? = answer("folders", { it }) {
        hasFolder = true
        null
    }

    private suspend fun <T> answer(name: String, failure: (RemoteProblem) -> T, action: () -> T): T {
        requests += name
        beforeRequest(name)
        return (problem?.let(failure) ?: action()).also { afterRequest() }
    }
}
