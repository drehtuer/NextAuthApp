package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import java.io.IOException
import java.security.cert.CertificateException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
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
    /** The [body] is null if it is larger than [MAX_FILE_SIZE]. */
    class Received(val code: Int, val headers: Headers, val body: ByteArray?) : Answer {
        val isSuccess get() = code in SUCCESS
    }

    class Failed(val problem: ConnectionProblem) : Answer
}

/** Sends [request] unless it would go over plain HTTP. */
internal suspend fun OkHttpClient.send(request: Request): Answer = try {
    if (request.url.isHttps) {
        withContext(Dispatchers.IO) {
            newCall(request).executeAsync().use { Answer.Received(it.code, it.headers, it.limitedBody()) }
        }
    } else {
        Answer.Failed(ConnectionProblem.NOT_HTTPS)
    }
} catch (e: IOException) {
    val isAboutCertificate = e.isAboutCertificate()
    Answer.Failed(if (isAboutCertificate) ConnectionProblem.UNTRUSTED_CERTIFICATE else ConnectionProblem.UNREACHABLE)
}

private fun Response.limitedBody(): ByteArray? =
    body.source().run { if (request(MAX_FILE_SIZE + 1L)) null else readByteArray() }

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
