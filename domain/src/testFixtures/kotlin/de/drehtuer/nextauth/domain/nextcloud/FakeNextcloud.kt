package de.drehtuer.nextauth.domain.nextcloud

/** A server with one user and one file, which is at every path. */
class FakeNextcloud : Nextcloud {
    override val logins = FakeLoginFlowService()
    val remote = FakeVaultRemote()

    /** The accounts and paths that were asked for. */
    val vaults = mutableListOf<Pair<NextcloudAccount, RemotePath>>()

    override fun vault(account: NextcloudAccount, path: RemotePath): VaultRemote {
        vaults += account to path
        return remote
    }
}
