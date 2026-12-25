package de.drehtuer.nextauth.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.settings.Settings

/** Saves what the user sets at once. */
class SettingsChange(private val settings: AppSettings) {
    /** What could not be saved. */
    private var unsaved by mutableStateOf<((Settings) -> Settings)?>(null)
    val hasFailed: Boolean get() = unsaved != null

    fun save(edit: (Settings) -> Settings) {
        unsaved = edit.takeUnless { settings.update(it) }
    }

    fun tryAgain() {
        unsaved?.let(::save)
    }

    /** Forgets what could not be saved. */
    fun giveUp() {
        unsaved = null
    }
}
