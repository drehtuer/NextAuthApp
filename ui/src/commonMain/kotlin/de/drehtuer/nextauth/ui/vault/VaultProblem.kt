package de.drehtuer.nextauth.ui.vault

import de.drehtuer.nextauth.domain.lock.FirstVaultResult
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.storageProblemText

/** Why there is no vault yet. */
sealed interface VaultProblem {
    data object FileNotReadable : VaultProblem

    data class NotOpened(val problem: DecodeProblem) : VaultProblem

    data class NotSaved(val isStorageFull: Boolean) : VaultProblem
}

internal fun FirstVaultResult.toProblem(): VaultProblem? = when (this) {
    FirstVaultResult.Stored -> null
    is FirstVaultResult.NotOpened -> VaultProblem.NotOpened(problem)
    is FirstVaultResult.NotSaved -> VaultProblem.NotSaved(isStorageFull)
}

internal val VaultProblem.notice: Notice
    get() = when (this) {
        VaultProblem.FileNotReadable -> Notice("The file could not be read", "Choose it again, or another one.")
        is VaultProblem.NotOpened -> problem.notice
        is VaultProblem.NotSaved -> Notice("The vault was not saved", storageProblemText(isStorageFull))
    }

/** Why a file did not open. */
internal val DecodeProblem.notice: Notice
    get() = when (this) {
        // This is said at the field, which has no room for more than the title.
        DecodeProblem.WRONG_PASSPHRASE ->
            Notice("Wrong passphrase, or the file also needs a key file or hardware key", "")
        DecodeProblem.UNKNOWN_FORMAT ->
            Notice("This is not a KeePass file", "Choose a file that ends with .kdbx.")
        DecodeProblem.DAMAGED -> Notice(
            "This file is damaged",
            "It cannot be opened. If you have another copy, for example on your Nextcloud, try that one.",
        )
        DecodeProblem.TOO_MUCH_MEMORY -> Notice(
            "This file needs too much memory",
            "Its settings ask for more than this phone gives an app. Lower them in your KeePass app and save the " +
                "file again.",
        )
        DecodeProblem.TOO_SLOW -> Notice(
            "This file takes too long to open",
            "Its settings ask for far more work than this phone can do. Lower them in your KeePass app and save the " +
                "file again.",
        )
    }
