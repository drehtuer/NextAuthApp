package de.drehtuer.nextauth.domain.vault

/** The vault file on the phone and its previous copy. All functions access the storage, so not on the main thread. */
interface VaultFiles {
    /** Whether the phone has a vault, or at least its previous copy. */
    fun exists(): Boolean

    /** The vault, or null if it is missing or cannot be read. */
    fun read(): ByteArray?

    /** The version before the last [replace]. It is only for the case that the vault is missing or damaged. */
    fun readPrevious(): ByteArray?

    /**
     * Stores [file] as the vault, and keeps the replaced version as the previous copy. Whenever this is interrupted or
     * fails, a complete vault remains: the new one or the one before.
     */
    fun replace(file: ByteArray): StoreResult

    /**
     * Makes the previous copy the vault again, and keeps it. This has to happen before the next [replace] if the vault
     * is missing or damaged, because that would replace the previous copy with the damaged vault.
     */
    fun restorePrevious(): StoreResult

    /**
     * Stores [file] as the vault, and keeps no version before it, because those open with an old passphrase. Whenever
     * this is interrupted or fails, the vault is the new one alone, or the one before.
     */
    fun replaceAll(file: ByteArray): StoreResult

    /**
     * Deletes the vault and its previous copy. The vault is deleted last, so that an interruption leaves it usable.
     * False if this failed.
     */
    fun delete(): Boolean
}

enum class StoreResult { STORED, STORAGE_FULL, FAILED }
