package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.Nextcloud
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.VaultRemote
import okhttp3.OkHttpClient

/** Nextcloud over a single HTTP client, so that its connections are used again. */
class OkHttpNextcloud internal constructor(private val client: OkHttpClient) : Nextcloud {
    constructor() : this(nextcloudClient())

    private class Known(val account: NextcloudAccount, val path: RemotePath, val vault: VaultRemote)

    private var last: Known? = null

    override val logins: LoginFlowService = NextcloudLoginFlowService(client)

    /** The same object for the same place, because it remembers what it has asked the server. */
    @Synchronized
    override fun vault(account: NextcloudAccount, path: RemotePath): VaultRemote {
        val known = last?.takeIf { it.account == account && it.path == path }
            ?: Known(account, path, NextcloudVaultRemote(client, account, path)).also { last = it }
        return known.vault
    }
}
