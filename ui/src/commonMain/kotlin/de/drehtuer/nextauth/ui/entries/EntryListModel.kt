package de.drehtuer.nextauth.ui.entries

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.CodeValidity
import de.drehtuer.nextauth.domain.otp.validityAt
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.ui.ScreenModel
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow

/** The code of an entry at one moment. */
data class CurrentCode(val digits: String, val validity: CodeValidity) {
    override fun toString(): String = "CurrentCode(hidden, $validity)"
}

/**
 * @param vault the open vault, or null after locking
 * @param now the phone's clock
 * @param added the entry that the user has just added, whose code is visible at once
 */
class EntryListModel(val vault: StateFlow<Vault?>, private val now: () -> Instant, added: UUID? = null) :
    ScreenModel {
    /** The entry whose code is visible. There is never more than one. */
    var revealed by mutableStateOf(added)
        private set

    /** The time that the visible code belongs to. It only goes on with [tick]. */
    private var time by mutableStateOf(now())

    /** The code that was copied last, as long as its entry is revealed, and when. */
    private var copied by mutableStateOf<String?>(null)
    private var copiedAt = time

    /** The entry whose adding was not confirmed yet. */
    private var news = added

    /** Shows the code of [entry] and hides the one before, or hides it if it is already visible. */
    fun toggle(entry: VaultEntry) {
        val hides = entry.id == revealed || entry.content.parameters == null
        revealed = if (hides) null else entry.id
        copied = null
        tick()
    }

    /** To be called again and again while a code is visible. */
    fun tick() {
        time = now()
    }

    /** Hides the code. */
    override fun left() {
        revealed = null
        copied = null
    }

    /** The code of [entry] if it is revealed. */
    fun codeOf(entry: VaultEntry): CurrentCode? = entry.content.parameters
        ?.takeIf { entry.id == revealed }
        ?.let { CurrentCode(it.codeAt(time), it.validityAt(time)) }

    /** Remembers that the code was copied, and returns the digits. */
    fun copy(code: CurrentCode): String = code.digits.also {
        copied = it
        copiedAt = now()
    }

    /** Whether exactly this code was copied a moment ago. */
    fun isCopied(code: CurrentCode): Boolean = code.digits == copied && time - copiedAt < CONFIRMATION_TIME

    /** The entry that the user has just added, only the first time. */
    fun takeNews(): VaultEntry? {
        val id = news
        news = null
        return vault.value?.entries?.find { it.id == id }
    }

    private companion object {
        val CONFIRMATION_TIME = 2.seconds
    }
}
