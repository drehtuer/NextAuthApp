package de.drehtuer.nextauth.ui.entries

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.vault.withMovedEntries
import de.drehtuer.nextauth.domain.vault.withRecycledEntries
import de.drehtuer.nextauth.ui.common.VaultChange
import java.util.UUID
import kotlin.time.Instant

/** Moving or deleting several entries at once. */
class SelectionModel(private val change: VaultChange, private val now: () -> Instant) {
    /** The selected entries, or null while nothing can be selected. */
    var selected by mutableStateOf<Set<UUID>?>(null)
        private set

    /** The empty folder for which the user selects entries of all other folders, or null. */
    var target by mutableStateOf<UUID?>(null)
        private set

    /** Where the entries go to, as chosen until now. */
    var destination by mutableStateOf<UUID?>(null)

    /** Whether the user is choosing the [destination]. */
    var isMoving by mutableStateOf(false)
        private set

    /** Whether the user is asked before the entries are deleted. */
    var isDeleting by mutableStateOf(false)

    fun start(vararg entries: UUID) {
        selected = entries.toSet()
        target = null
    }

    /** Lets the user select entries of all other folders for [folder]. */
    fun startFor(folder: UUID) {
        start()
        target = folder
    }

    fun stop() {
        selected = null
        isMoving = false
    }

    fun toggle(entry: UUID) {
        selected = selected?.let { if (entry in it) it - entry else it + entry }
    }

    fun selectAll(entries: Set<UUID>) {
        selected = entries
    }

    fun chooseDestination() {
        destination = target
        isMoving = true
    }

    fun cancelMoving() {
        isMoving = false
    }

    fun move() {
        val entries = selected ?: return
        val folder = destination ?: return
        isMoving = false
        change.save(::stop) { it.withMovedEntries(entries, folder, now()) }
    }

    /** Moves the entries to the recycle bin after the user was asked. */
    fun delete() {
        val entries = selected ?: return
        isDeleting = false
        change.save(::stop) { it.withRecycledEntries(entries, newBin = UUID.randomUUID(), now()) }
    }
}
