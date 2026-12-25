package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.withFolder
import de.drehtuer.nextauth.domain.vault.withRecycledFolder
import de.drehtuer.nextauth.domain.vault.withRenamedFolder
import de.drehtuer.nextauth.ui.common.TypedProblem
import de.drehtuer.nextauth.ui.common.VaultChange
import java.util.UUID
import kotlin.time.Instant

/**
 * The name that the user types for a folder.
 *
 * @property folder the folder that is renamed, or null for a new one
 */
class FolderNaming(val folder: VaultFolder?, internal val save: (String) -> Unit) {
    val name = TextFieldState(folder?.name.orEmpty())
    val problem = TypedProblem<String>(name)
}

/** Creating, renaming and deleting folders in the list. */
class FoldersModel(
    private val change: VaultChange,
    private val now: () -> Instant,
    private val position: ListPosition,
) {
    /** The name that the user is typing, or null. */
    var naming by mutableStateOf<FolderNaming?>(null)
        private set

    /** The folder that the user is asked about before it is deleted. */
    var deleting by mutableStateOf<VaultFolder?>(null)

    /** Asks for the name of a new folder in [parent]. After it was saved, [onCreated] gets its ID. */
    fun create(parent: UUID, onCreated: (UUID) -> Unit = {}) {
        naming = FolderNaming(folder = null) { name ->
            val id = UUID.randomUUID()
            change.save({ onCreated(id) }) { it.withFolder(id, name, parent, now()) }
        }
    }

    fun rename(folder: VaultFolder) {
        naming = FolderNaming(folder) { name -> change.save { it.withRenamedFolder(folder.id, name, now()) } }
    }

    fun cancelNaming() {
        naming = null
    }

    fun saveName() {
        val naming = naming ?: return
        val name = naming.name.text.toString()
        if (name.isBlank()) {
            naming.problem.current = "Enter a name"
        } else {
            this.naming = null
            naming.save(name)
        }
    }

    /** Moves the folder to the recycle bin after the user was asked, and shows the one above it. */
    fun delete() {
        val folder = deleting ?: return
        deleting = null
        change.save({ position.folder = folder.parent }) {
            it.withRecycledFolder(folder.id, newBin = UUID.randomUUID(), now())
        }
    }
}
