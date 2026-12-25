package de.drehtuer.nextauth.domain.nextcloud

/** The access to every Nextcloud server. */
interface Nextcloud {
    val logins: LoginFlowService

    /** The vault file at [path] in the files of [account]. */
    fun vault(account: NextcloudAccount, path: RemotePath): VaultRemote
}
