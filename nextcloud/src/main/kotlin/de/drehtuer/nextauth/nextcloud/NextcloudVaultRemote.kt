package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.DownloadResult
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.UploadResult
import de.drehtuer.nextauth.domain.nextcloud.VaultRemote
import java.net.HttpURLConnection.HTTP_BAD_METHOD
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.net.HttpURLConnection.HTTP_PRECON_FAILED
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** The vault file at [path] in the files of [account], accessed by WebDAV. */
internal class NextcloudVaultRemote(
    private val client: OkHttpClient,
    private val account: NextcloudAccount,
    private val path: RemotePath,
) : VaultRemote {
    /** The folder of the user, after the server has told the user ID. */
    private var home: HttpUrl? = null

    override suspend fun download(knownEtag: String?): DownloadResult {
        val known = knownEtag?.takeIf(::isUsableEtag)
        val answer = sendFor(path.folders + path.file, Limit.FILE) {
            // Compression by a proxy would change the ETag.
            header("Accept-Encoding", "identity")
            if (known != null) header("If-None-Match", known)
        }
        return when (answer) {
            is Reply.Problem -> DownloadResult.Failed(answer.problem)
            is Reply.Usable -> answer.answer.toDownload(isConditional = known != null)
        }
    }

    private fun Answer.Received.toDownload(isConditional: Boolean): DownloadResult {
        val etag = etag()
        return when {
            code == HTTP_NOT_MODIFIED && isConditional -> DownloadResult.Unchanged
            code == HTTP_NOT_FOUND -> DownloadResult.Missing
            !isSuccess -> DownloadResult.Failed(problem())
            // For a folder, Nextcloud answers with a page that has no ETag.
            body == null || etag == null -> DownloadResult.Failed(RemoteProblem.NOT_A_VAULT)
            else -> DownloadResult.Downloaded(body, etag, age())
        }
    }

    override suspend fun upload(file: ByteArray, replaces: String?): UploadResult {
        val answer = sendFor(path.folders + path.file, Limit.FILE) {
            put(file.toRequestBody(CONTENT_TYPE))
            if (replaces == null) header("If-None-Match", "*") else header("If-Match", replaces)
        }
        return when (answer) {
            is Reply.Problem -> UploadResult.Failed(answer.problem)
            is Reply.Usable -> answer.answer.toUpload()
        }
    }

    private fun Answer.Received.toUpload(): UploadResult = when {
        isSuccess -> UploadResult.Uploaded(etag())
        code == HTTP_PRECON_FAILED -> UploadResult.Changed
        code == HTTP_NOT_FOUND || code == HTTP_CONFLICT -> UploadResult.FolderMissing
        else -> UploadResult.Failed(problem())
    }

    override suspend fun createFolders(): RemoteProblem? = path.folders.indices.firstNotNullOfOrNull { last ->
        when (val answer = sendFor(path.folders.take(last + 1)) { method("MKCOL", null) }) {
            is Reply.Problem -> answer.problem
            // Something with this name exists already.
            is Reply.Usable -> answer.answer.run { if (isSuccess || code == HTTP_BAD_METHOD) null else problem() }
        }
    }

    private sealed interface Reply {
        class Usable(val answer: Answer.Received) : Reply

        class Problem(val problem: RemoteProblem) : Reply
    }

    /** Sends a request about the file or folder with the given [names], one below the other. */
    private suspend fun sendFor(
        names: List<String>,
        limit: Limit = Limit.SHORT,
        configure: Request.Builder.() -> Unit,
    ): Reply {
        val home = home ?: when (val found = findHome()) {
            is Home.Problem -> return Reply.Problem(found.problem)
            is Home.Found -> found.url.also { this.home = it }
        }
        val url = home.newBuilder().apply { names.forEach(::addPathSegment) }.build()
        return send(Request.Builder().url(url).apply(configure), limit)
    }

    private sealed interface Home {
        class Found(val url: HttpUrl) : Home

        class Problem(val problem: RemoteProblem) : Home
    }

    private suspend fun findHome(): Home {
        val server = account.serverUrl.toHttpUrlOrNull() ?: return Home.Problem(RemoteProblem.SERVER_ERROR)
        return when (val user = findUser(server)) {
            is Reply.Problem -> Home.Problem(user.problem)
            is Reply.Usable -> user.answer.read<UserAnswer>()?.let { Home.Found(server.homeOf(it.ocs.data.id)) }
                ?: Home.Problem(user.answer.problem())
        }
    }

    /** The path contains the user ID, which can be another one than the login name, for example a mail address. */
    private suspend fun findUser(server: HttpUrl): Reply {
        val url = server.newBuilder()
            .addPathSegments("ocs/v2.php/cloud/user")
            .addQueryParameter("format", "json")
            .build()
        return send(Request.Builder().url(url).header("OCS-APIRequest", "true"))
    }

    private fun HttpUrl.homeOf(user: String) = newBuilder()
        .addPathSegments("remote.php/dav/files")
        .addPathSegment(user)
        .build()

    private suspend fun send(request: Request.Builder, limit: Limit = Limit.SHORT): Reply =
        when (val answer = client.send(request.authorize(account).build(), limit)) {
            is Answer.Received -> Reply.Usable(answer)
            is Answer.Failed -> Reply.Problem(
                when (answer.problem) {
                    ConnectionProblem.UNREACHABLE -> RemoteProblem.UNREACHABLE
                    ConnectionProblem.UNTRUSTED_CERTIFICATE -> RemoteProblem.UNTRUSTED_CERTIFICATE
                    // The login accepts only HTTPS, so this is no address from there.
                    ConnectionProblem.NOT_HTTPS -> RemoteProblem.SERVER_ERROR
                },
            )
        }

    private fun Answer.Received.problem() = when (code) {
        HTTP_UNAUTHORIZED -> RemoteProblem.ACCESS_REJECTED
        HTTP_LOCKED -> RemoteProblem.LOCKED
        HTTP_INSUFFICIENT_STORAGE -> RemoteProblem.STORAGE_FULL
        else -> RemoteProblem.SERVER_ERROR
    }

    private fun Answer.Received.age(): Duration? {
        val now = headers.getDate("Date")
        val modified = headers.getDate("Last-Modified")
        return if (now == null || modified == null) null else (now.time - modified.time).milliseconds
    }

    private companion object {
        val CONTENT_TYPE = "application/octet-stream".toMediaType()
        const val HTTP_LOCKED = 423
        const val HTTP_INSUFFICIENT_STORAGE = 507
    }
}

@Serializable
private class UserAnswer(val ocs: Ocs) {
    @Serializable
    class Ocs(val data: User)

    @Serializable
    class User(val id: String)
}

private const val MAX_ETAG_LENGTH = 256

/** Some proxies mark the ETag as weak, but the server compares it with its own one, which is not. */
private fun Answer.Received.etag(): String? = headers["ETag"]?.removePrefix("W/")?.takeIf(::isUsableEtag)

/** OkHttp reads others too, but refuses to send them. */
private fun isUsableEtag(etag: String) = etag.length in 1..MAX_ETAG_LENGTH && etag.all { it in '!'..'~' }
