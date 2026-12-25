package de.drehtuer.nextauth.domain.nextcloud

import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultSession
import kotlin.time.Instant

/** Stores the account. Each save is atomic and on the disk when it returns. The app password is encrypted. */
interface CredentialStore {
    /** The stored account, or null if there is none or it cannot be read. */
    fun load(): NextcloudAccount?

    /** Whose account is stored. This is also known if its app password cannot be read any more. */
    fun name(): AccountName?

    /** False if this failed. */
    fun save(account: NextcloudAccount): Boolean

    fun delete(): Boolean
}

/**
 * The vault file that was found at the chosen path.
 *
 * @property isPhoneEmpty whether the phone has no vault, so that the file can be opened. Otherwise it is only merged
 * @property hasSamePassphrase whether it opens with the passphrase of the phone's vault. Otherwise merging changes that
 * @property lastChanged null if the server did not say it
 */
data class FoundVault(val isPhoneEmpty: Boolean, val hasSamePassphrase: Boolean, val lastChanged: Instant? = null)

sealed interface ConnectProblem {
    data object InvalidPath : ConnectProblem

    /** Neither the server nor the phone has a vault. */
    data object NoVault : ConnectProblem

    data object WrongPassphrase : ConnectProblem

    data object AccessRejected : ConnectProblem

    data class Other(val problem: SyncProblem) : ConnectProblem
}

sealed interface ConnectResult {
    /** Everything is stored. The vault is open in [openedVault] if the phone had none before. */
    data class Connected(val openedVault: VaultSession? = null) : ConnectResult

    data class Found(val vault: FoundVault) : ConnectResult

    /** The [problem] is null if the app was locked meanwhile. */
    data class Failed(val problem: ConnectProblem?) : ConnectResult
}

/** Connects the vault on this phone with the file at a path on the server. */
interface Connector {
    /** Uploads the phone's vault if there is no file at [path]. Never changes a file that is there. */
    suspend fun check(account: NextcloudAccount, path: RemotePath): ConnectResult

    /** Opens the file at [path] with [hash], or merges it if the phone has a vault. */
    suspend fun useExisting(account: NextcloudAccount, path: RemotePath, hash: PassphraseHash): ConnectResult

    /** Replaces the app password of a connection that exists. */
    suspend fun renew(account: NextcloudAccount): ConnectResult

    /**
     * Takes back what was stored for [account], because the user has cancelled. A vault that was taken from the server
     * is removed only if the phone was empty before ([removesVault]).
     */
    suspend fun forget(account: NextcloudAccount, removesVault: Boolean)
}
