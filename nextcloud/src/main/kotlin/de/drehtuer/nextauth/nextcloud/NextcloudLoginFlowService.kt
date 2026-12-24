package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.LoginStart
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.ServerAddress
import de.drehtuer.nextauth.domain.nextcloud.StartResult
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody

/**
 * [Login Flow v2](https://docs.nextcloud.com/server/latest/developer_manual/client_apis/LoginFlow/) of a Nextcloud
 * server.
 */
class NextcloudLoginFlowService internal constructor(private val client: OkHttpClient) : LoginFlowService {
    constructor() : this(nextcloudClient())

    override suspend fun start(serverUrl: String): StartResult {
        val request = Request.Builder().url("$serverUrl/index.php/login/v2").post(RequestBody.EMPTY).build()
        return when (val answer = client.send(request)) {
            is Answer.Failed -> StartResult.Failed(answer.problem)
            is Answer.Received -> {
                val login = answer.read<StartedLogin>()
                when {
                    answer.code >= HTTP_INTERNAL_ERROR -> StartResult.Failed(LoginProblem.SERVER_ERROR)
                    login == null -> StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)
                    !isHttps(login.login) || !isHttps(login.poll.endpoint) -> StartResult.Failed(LoginProblem.NOT_HTTPS)
                    else -> StartResult.Started(LoginStart(login.login, login.poll.endpoint, login.poll.token))
                }
            }
        }
    }

    override suspend fun poll(start: LoginStart): PollResult {
        val form = FormBody.Builder().add("token", start.pollToken).build()
        return when (val answer = client.send(Request.Builder().url(start.pollUrl).post(form).build())) {
            is Answer.Failed -> PollResult.Failed(answer.problem)
            is Answer.Received -> when (answer.code) {
                HTTP_NOT_FOUND -> PollResult.NotYet
                else -> answer.read<GrantedAccess>()?.toResult() ?: PollResult.Failed(LoginProblem.SERVER_ERROR)
            }
        }
    }

    override suspend fun revoke(account: NextcloudAccount): Boolean {
        val request = Request.Builder()
            .url("${account.serverUrl}/ocs/v2.php/core/apppassword")
            .header("OCS-APIRequest", "true")
            .header("Authorization", Credentials.basic(account.loginName, account.appPassword, Charsets.UTF_8))
            .delete()
            .build()
        val answer = client.send(request)
        return answer is Answer.Received && (answer.isSuccess || answer.code == HTTP_UNAUTHORIZED)
    }

    private fun isHttps(url: String) = url.startsWith("https://", ignoreCase = true)

    private fun GrantedAccess.toResult() = when (val address = ServerAddress.parse(server)) {
        is ServerAddress.Valid -> PollResult.Granted(NextcloudAccount(address.url, loginName, appPassword))
        is ServerAddress.Invalid -> PollResult.Failed(address.problem)
    }

    /** The content of a successful answer, or null if it is not what the app expects. */
    private inline fun <reified T> Answer.Received.read(): T? = try {
        if (isSuccess) JSON.decodeFromString<T>(body) else null
    } catch (_: SerializationException) {
        // Its message quotes the answer, so it is not passed on.
        null
    }

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private class StartedLogin(val login: String, val poll: Poll) {
    @Serializable
    class Poll(val token: String, val endpoint: String)
}

@Serializable
private class GrantedAccess(val server: String, val loginName: String, val appPassword: String)
