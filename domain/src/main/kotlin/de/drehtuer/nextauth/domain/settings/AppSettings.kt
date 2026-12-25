package de.drehtuer.nextauth.domain.settings

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.lock.RemovableData
import de.drehtuer.nextauth.domain.vault.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the user has chosen on this phone.
 *
 * @property isQuickUnlockChosen whether the user has decided about quick unlock, which can also be against it
 */
data class Settings(
    val lockTime: LockTime = LockTime.DEFAULT,
    val isQuickUnlockChosen: Boolean = false,
    val sortOrder: SortOrder = SortOrder(),
)

/** Stores the [Settings]. Each save is atomic and on the disk when it returns. */
interface SettingsStore {
    /** The stored settings, or null if there are none or they cannot be read. */
    fun load(): Settings?

    /** False if this failed. The settings are those from before then. */
    fun save(settings: Settings): Boolean

    fun delete(): Boolean
}

/** The settings of the app, which has a single instance of this. They are removed together with the vault. */
class AppSettings(private val store: SettingsStore) : RemovableData {
    private val state = MutableStateFlow(store.load() ?: Settings())

    val current: StateFlow<Settings> = state.asStateFlow()

    /** Applies [change] and saves the result. False if this failed, and then nothing has changed. */
    @Synchronized
    fun update(change: (Settings) -> Settings): Boolean {
        val settings = change(state.value)
        return store.save(settings).also { if (it) state.value = settings }
    }

    override suspend fun remove(): Boolean = store.delete().also { if (it) state.value = Settings() }
}
