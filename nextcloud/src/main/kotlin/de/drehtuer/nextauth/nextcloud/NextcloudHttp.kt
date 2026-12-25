package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import java.io.IOException
import java.security.cert.CertificateException
import java.util.concurrent.TimeUnit.MILLISECONDS
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Credentials
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.coroutines.executeAsync

/** The name of the app in Nextcloud's list of devices and sessions. */
private const val USER_AGENT = "NextAuth (Android)"

/** Far more than any vault needs. Keeps another file from filling the memory. */
internal const val MAX_FILE_SIZE = 32 * 1024 * 1024

/**
 * How long a request may take from the beginning to the end, and how large its answer may be. Without this, a server
 * that sends a little from time to time would keep the app waiting for ever.
 */
internal class Limit(val time: Duration, val size: Int) {
    companion object {
        /** For everything but the vault. */
        val SHORT = Limit(20.seconds, size = 64 * 1024)
        val FILE = Limit(2.minutes, MAX_FILE_SIZE)
    }
}

/** A client that follows no redirects, so that nothing is sent to another place. [configure] is for tests. */
internal fun nextcloudClient(configure: OkHttpClient.Builder.() -> Unit = {}): OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .cache(null)
    .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
    .apply(configure)
    .build()

internal enum class ConnectionProblem { NOT_HTTPS, UNREACHABLE, UNTRUSTED_CERTIFICATE }

/** What came back for a request. The text form leaves out the content, which can contain a secret. */
internal sealed interface Answer {
    /** The [body] is null if it is larger than the [Limit]. */
    class Received(val code: Int, val headers: Headers, val body: ByteArray?) : Answer {
        val isSuccess get() = code in SUCCESS
    }

    class Failed(val problem: ConnectionProblem) : Answer
}

/** Sends [request] unless it would go over plain HTTP. */
internal suspend fun OkHttpClient.send(request: Request, limit: Limit = Limit.SHORT): Answer = try {
    if (request.url.isHttps) {
        withContext(Dispatchers.IO) {
            val call = newCall(request).apply { timeout().timeout(limit.time.inWholeMilliseconds, MILLISECONDS) }
            call.cancelledWithCoroutine {
                executeAsync().use { Answer.Received(it.code, it.headers, it.limitedBody(limit.size)) }
            }
        }
    } else {
        Answer.Failed(ConnectionProblem.NOT_HTTPS)
    }
} catch (e: IOException) {
    val isAboutCertificate = e.isAboutCertificate()
    Answer.Failed(if (isAboutCertificate) ConnectionProblem.UNTRUSTED_CERTIFICATE else ConnectionProblem.UNREACHABLE)
}

/** Reading the answer blocks its thread, and ends early only if the call is cancelled. */
private suspend fun <T> Call.cancelledWithCoroutine(run: suspend Call.() -> T): T = coroutineScope {
    var isDone = false
    val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            if (!isDone) this@cancelledWithCoroutine.cancel()
        }
    }
    try {
        run().also { isDone = true }
    } finally {
        watcher.cancel()
    }
}

private fun Response.limitedBody(size: Int): ByteArray? =
    body.source().run { if (request(size + 1L)) null else readByteArray() }

internal fun Request.Builder.authorize(account: NextcloudAccount) =
    header("Authorization", Credentials.basic(account.loginName, account.appPassword, Charsets.UTF_8))

/** The JSON content of a successful answer, or null if it is not what the app expects. */
internal inline fun <reified T> Answer.Received.read(): T? = try {
    if (isSuccess && body != null) JSON.decodeFromString<T>(body.decodeToString()) else null
} catch (_: SerializationException) {
    // Its message quotes the answer, so it is not passed on.
    null
}

/**
 * Whether the certificate is not trusted, or is one for another server. OkHttp tries every address of the server, and
 * the failures of all but one of them are suppressed ones.
 */
private fun Throwable.isAboutCertificate(): Boolean = this is CertificateException ||
    this is SSLPeerUnverifiedException ||
    cause?.isAboutCertificate() == true ||
    suppressed.any { it.isAboutCertificate() }

private val SUCCESS = 200..299

internal val JSON = Json { ignoreUnknownKeys = true }
