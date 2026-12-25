package de.drehtuer.nextauth.nextcloud

import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import okio.Buffer

/** A server with a certificate for [host] that only [client] trusts. */
internal class HttpsServer(host: String = "localhost") : AutoCloseable {
    private val certificate = HeldCertificate.Builder().addSubjectAlternativeName(host).build()
    private val server = MockWebServer().apply {
        useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build().sslSocketFactory())
        start()
    }

    /** The client of the app, except that it trusts this server. */
    val client: OkHttpClient = nextcloudClient {
        val trusting = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        sslSocketFactory(trusting.sslSocketFactory(), trusting.trustManager)
        readTimeout(500, TimeUnit.MILLISECONDS)
    }

    val url = "https://localhost:${server.port}"
    val requestCount get() = server.requestCount

    fun answer(code: Int = 200, body: String = "", vararg headers: Pair<String, String>) =
        answer(code, body.encodeToByteArray(), *headers)

    fun answer(code: Int, body: ByteArray, vararg headers: Pair<String, String>) {
        val response = MockResponse.Builder().code(code).body(Buffer().write(body))
        for ((name, value) in headers) response.addHeaderLenient(name, value)
        server.enqueue(response.build())
    }

    fun answerSlowly() {
        server.enqueue(MockResponse.Builder().headersDelay(2, TimeUnit.SECONDS).build())
    }

    /** One byte every 200 ms, which no time limit for a single read notices. */
    fun answerInPieces() {
        val body = "x".repeat(50)
        server.enqueue(MockResponse.Builder().body(body).throttleBody(1, 200, TimeUnit.MILLISECONDS).build())
    }

    fun request(): RecordedRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS)) { "There was no request" }

    override fun close() = server.close()
}
