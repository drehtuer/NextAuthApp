package de.drehtuer.nextauth.domain.vault

/** What the phone stores for the passphrase of the vault, and what has to change together with it. */
interface PassphraseRecords {
    /**
     * Stores the data for [newHash] beside that for [currentHash], so that both passphrases find it. False if this
     * failed.
     */
    suspend fun add(currentHash: PassphraseHash, newHash: PassphraseHash): Boolean

    /** Deletes the data of all other passphrases than that of [hash], if there is data for it. */
    suspend fun keepOnly(hash: PassphraseHash)
}
