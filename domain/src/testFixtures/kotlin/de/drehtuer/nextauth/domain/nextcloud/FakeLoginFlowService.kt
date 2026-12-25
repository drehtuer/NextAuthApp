package de.drehtuer.nextauth.domain.nextcloud

val TEST_LOGIN = LoginStart(
    loginUrl = "https://cloud.example.org/login/v2/flow/page-token",
    pollUrl = "https://cloud.example.org/login/v2/poll",
    pollToken = "poll-token",
)

val TEST_ACCOUNT = NextcloudAccount("https://cloud.example.org", "alice", "app-password")

/** Answers as told and records the requests. */
class FakeLoginFlowService : LoginFlowService {
    var startResult: StartResult = StartResult.Started(TEST_LOGIN)
    var pollResult: PollResult = PollResult.NotYet

    /** Whether the server can be reached for revoking an app password. */
    var canRevoke = true
    val requests = mutableListOf<String>()

    /** Runs while a request is on its way. */
    var duringRequest: suspend () -> Unit = {}

    override suspend fun start(serverUrl: String): StartResult {
        requests += "start $serverUrl"
        duringRequest()
        return startResult
    }

    override suspend fun poll(start: LoginStart): PollResult {
        requests += "poll ${start.pollToken}"
        duringRequest()
        return pollResult
    }

    override suspend fun revoke(account: NextcloudAccount): Boolean {
        requests += "revoke ${account.appPassword}"
        duringRequest()
        return canRevoke
    }
}
