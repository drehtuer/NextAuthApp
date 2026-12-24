package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import java.io.IOException
import java.security.cert.CertificateException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync

/** The name of the app in Nextcloud's list of devices and sessions. */
private const val USER_AGENT = "NextAuth (Android)"

/** A client that follows no redirects, so that nothing is sent to another place. [configure] is for tests. */
internal fun nextcloudClient(configure: OkHttpClient.Builder.() -> Unit = {}): OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .cache(null)
    .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
    .apply(configure)
    .build()

/** What came back for a request. The text form leaves out the [Received.body], which can contain a secret. */
internal sealed interface Answer {
    class Received(val code: Int, val body: String) : Answer {
        val isSuccess get() = code in SUCCESS
    }

    class Failed(val problem: LoginProblem) : Answer
}

/** Sends [request] unless it would go over plain HTTP. */
internal suspend fun OkHttpClient.send(request: Request): Answer = try {
    if (request.url.isHttps) {
        withContext(Dispatchers.IO) {
            newCall(request).executeAsync().use { Answer.Received(it.code, it.body.string()) }
        }
    } else {
        Answer.Failed(LoginProblem.NOT_HTTPS)
    }
} catch (e: IOException) {
    Answer.Failed(if (e.isAboutCertificate()) LoginProblem.UNTRUSTED_CERTIFICATE else LoginProblem.UNREACHABLE)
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
