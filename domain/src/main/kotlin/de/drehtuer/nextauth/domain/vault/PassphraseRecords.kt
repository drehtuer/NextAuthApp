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

    /** Whether [hash] is known to have opened the vault before [currentHash] did. */
    fun wasUsed(currentHash: PassphraseHash, hash: PassphraseHash): Boolean = false
}

/** Several records that change together. */
class CombinedPassphraseRecords(private vararg val records: PassphraseRecords) : PassphraseRecords {
    override suspend fun add(currentHash: PassphraseHash, newHash: PassphraseHash): Boolean =
        records.all { it.add(currentHash, newHash) }.also { if (!it) keepOnly(currentHash) }

    override suspend fun keepOnly(hash: PassphraseHash) = records.forEach { it.keepOnly(hash) }

    override fun wasUsed(currentHash: PassphraseHash, hash: PassphraseHash) =
        records.any { it.wasUsed(currentHash, hash) }
}
