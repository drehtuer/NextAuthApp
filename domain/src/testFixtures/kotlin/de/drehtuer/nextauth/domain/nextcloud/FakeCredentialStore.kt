package de.drehtuer.nextauth.domain.nextcloud

/** Keeps the account in memory. While [fails] is set, nothing can be saved or deleted. */
class FakeCredentialStore(var account: NextcloudAccount? = null) : CredentialStore {
    var fails = false

    /** Whether the key for the app password still exists. */
    var isReadable = true

    override fun load() = account.takeIf { isReadable }

    override fun name() = account?.run { AccountName(serverUrl, loginName) }

    override fun save(account: NextcloudAccount): Boolean {
        if (!fails) this.account = account
        return !fails
    }

    override fun delete(): Boolean {
        if (!fails) account = null
        return !fails
    }
}
