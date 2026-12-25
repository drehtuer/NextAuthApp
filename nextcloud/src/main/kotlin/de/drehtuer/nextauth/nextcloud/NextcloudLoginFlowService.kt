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
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody

/**
 * [Login Flow v2](https://docs.nextcloud.com/server/latest/developer_manual/client_apis/LoginFlow/) of a Nextcloud
 * server.
 */
internal class NextcloudLoginFlowService(private val client: OkHttpClient) : LoginFlowService {
    override suspend fun start(serverUrl: String): StartResult {
        val url = "$serverUrl/index.php/login/v2".toHttpUrlOrNull()
            ?: return StartResult.Failed(LoginProblem.MALFORMED_ADDRESS)
        val request = Request.Builder().url(url).post(RequestBody.EMPTY).build()
        return when (val answer = client.send(request)) {
            is Answer.Failed -> StartResult.Failed(answer.problem.toLoginProblem())
            is Answer.Received -> {
                val login = answer.read<StartedLogin>()
                when {
                    answer.code >= HTTP_INTERNAL_ERROR -> StartResult.Failed(LoginProblem.SERVER_ERROR)
                    login == null -> StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)
                    else -> login.toResult()
                }
            }
        }
    }

    override suspend fun poll(start: LoginStart): PollResult {
        val url = start.pollUrl.toHttpUrlOrNull() ?: return PollResult.Failed(LoginProblem.SERVER_ERROR)
        val form = FormBody.Builder().add("token", start.pollToken).build()
        return when (val answer = client.send(Request.Builder().url(url).post(form).build())) {
            is Answer.Failed -> PollResult.Failed(answer.problem.toLoginProblem())
            is Answer.Received -> when (answer.code) {
                HTTP_NOT_FOUND -> PollResult.NotYet
                else -> answer.read<GrantedAccess>()?.toResult() ?: PollResult.Failed(LoginProblem.SERVER_ERROR)
            }
        }
    }

    override suspend fun revoke(account: NextcloudAccount): Boolean {
        val url = "${account.serverUrl}/ocs/v2.php/core/apppassword".toHttpUrlOrNull() ?: return false
        val request = Request.Builder()
            .url(url)
            .header("OCS-APIRequest", "true")
            .authorize(account)
            .delete()
            .build()
        val answer = client.send(request)
        return answer is Answer.Received && (answer.isSuccess || answer.code == HTTP_UNAUTHORIZED)
    }

    private fun StartedLogin.toResult(): StartResult {
        val page = login.toHttpUrlOrNull()
        val endpoint = poll.endpoint.toHttpUrlOrNull()
        return when {
            page == null || endpoint == null -> StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)
            !page.isHttps || !endpoint.isHttps -> StartResult.Failed(LoginProblem.NOT_HTTPS)
            else -> StartResult.Started(LoginStart(page.toString(), endpoint.toString(), poll.token))
        }
    }

    private fun GrantedAccess.toResult(): PollResult {
        val address = ServerAddress.parse(server)
        return when {
            address is ServerAddress.Invalid -> PollResult.Failed(address.problem)
            appPassword.length > MAX_PASSWORD_LENGTH -> PollResult.Failed(LoginProblem.SERVER_ERROR)
            else -> PollResult.Granted(NextcloudAccount((address as ServerAddress.Valid).url, loginName, appPassword))
        }
    }

    private fun ConnectionProblem.toLoginProblem() = when (this) {
        ConnectionProblem.NOT_HTTPS -> LoginProblem.NOT_HTTPS
        ConnectionProblem.UNREACHABLE -> LoginProblem.UNREACHABLE
        ConnectionProblem.UNTRUSTED_CERTIFICATE -> LoginProblem.UNTRUSTED_CERTIFICATE
    }

    private companion object {
        /** Nextcloud's have 72 characters. A longer one than this could not be stored. */
        const val MAX_PASSWORD_LENGTH = 512
    }
}

@Serializable
private class StartedLogin(val login: String, val poll: Poll) {
    @Serializable
    class Poll(val token: String, val endpoint: String)
}

@Serializable
private class GrantedAccess(val server: String, val loginName: String, val appPassword: String)
