package de.drehtuer.nextauth.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.ui.AppServices
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.SettingsChange
import de.drehtuer.nextauth.ui.common.fileDateText
import de.drehtuer.nextauth.ui.sync.SyncModel
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** Whether the copy called [name] was saved. */
data class CopyOutcome(val name: String, val isSaved: Boolean)

/**
 * @param quickUnlock the active method
 * @param copy the outcome of an export that the user does not know yet
 */
class SettingsModel(
    services: AppServices,
    val vault: StateFlow<Vault?>,
    val quickUnlock: QuickUnlockMethod,
    copy: CopyOutcome?,
    scope: CoroutineScope,
) : ScreenModel {
    private val now = services.now
    val settings: StateFlow<Settings> = services.settings.current
    val saving = SettingsChange(services.settings)

    val sync = SyncModel(services)
    val disconnect = DisconnectModel(services.connection, scope)
    override val isBusy: Boolean get() = disconnect.isRunning

    /** The outcome of the last export. */
    var copy by mutableStateOf(copy)

    override fun left() = sync.left()

    fun setLockTime(time: LockTime) = saving.save { it.copy(lockTime = time) }

    /** Begins to export, and returns a name for the copy. */
    fun startCopy(): String {
        copy = null
        return copyName(now())
    }
}

/** What an exported copy is called. */
internal fun copyName(now: Instant): String = "auth-${fileDateText(now)}.kdbx"
