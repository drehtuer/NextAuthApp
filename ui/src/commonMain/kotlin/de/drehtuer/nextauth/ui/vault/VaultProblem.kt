package de.drehtuer.nextauth.ui.vault

import de.drehtuer.nextauth.domain.lock.FirstVaultResult
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.MIN_PASSPHRASE_LENGTH
import de.drehtuer.nextauth.domain.vault.PassphraseProblem

/** Why there is no vault yet. */
sealed interface VaultProblem {
    data class Passphrase(val problem: PassphraseProblem) : VaultProblem

    /** The user has not confirmed that the passphrase is stored elsewhere. */
    data object NotConfirmed : VaultProblem

    data object FileNotReadable : VaultProblem

    data class NotOpened(val problem: DecodeProblem) : VaultProblem

    data class NotSaved(val isStorageFull: Boolean) : VaultProblem
}

internal fun FirstVaultResult.toProblem(): VaultProblem? = when (this) {
    FirstVaultResult.Stored -> null
    is FirstVaultResult.NotOpened -> VaultProblem.NotOpened(problem)
    is FirstVaultResult.NotSaved -> VaultProblem.NotSaved(isStorageFull)
}

internal val VaultProblem.text: String
    get() = when (this) {
        is VaultProblem.Passphrase -> when (problem) {
            PassphraseProblem.TOO_SHORT -> "The passphrase needs at least $MIN_PASSPHRASE_LENGTH characters"
            PassphraseProblem.DIFFERENT -> "The two passphrases differ"
        }
        VaultProblem.NotConfirmed -> "Confirm that the passphrase is stored elsewhere"
        VaultProblem.FileNotReadable -> "The file could not be read"
        is VaultProblem.NotOpened -> when (problem) {
            DecodeProblem.WRONG_PASSPHRASE -> "Wrong passphrase, or the file also needs a key file or hardware key"
            DecodeProblem.UNKNOWN_FORMAT -> "This is not a KeePass file"
            DecodeProblem.DAMAGED -> "The file is damaged"
            DecodeProblem.TOO_MUCH_MEMORY -> "Opening this file needs more memory than the phone gives the app"
        }
        is VaultProblem.NotSaved ->
            if (isStorageFull) "The vault was not saved, because the storage is full" else "The vault was not saved"
    }
