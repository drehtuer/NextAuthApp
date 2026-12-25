package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.usedFolder
import java.util.UUID

/** Where the user is in the list. It stays the same while the user looks at another screen, until the app is locked. */
class ListPosition(folder: UUID? = null) {
    /** The folder that is open, or null for the top level. */
    var folder by mutableStateOf(folder)

    /** What the user searches for, or null if nothing is searched. */
    var search by mutableStateOf<TextFieldState?>(null)

    /** The open folder of [vault], or the top level if another device has deleted it. */
    fun folderIn(vault: Vault): VaultFolder = vault.usedFolder(folder) ?: vault.topLevel
}
