package de.drehtuer.nextauth.ui

/** What only the platform can do for the screens. */
interface Platform {
    /** Lets the user choose a KeePass file. The answer goes to [AppModel.vaultFileChosen]. */
    fun pickVaultFile()
}
