package de.drehtuer.nextauth.domain.settings

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AppSettingsTest {
    private val store = FakeSettingsStore()
    private val changed = Settings(LockTime.FIVE_MINUTES, isQuickUnlockChosen = true, SortOrder(EntryOrder.ADDED))

    @Test
    fun `starts with the default values or the stored ones`() {
        assertEquals(Settings(LockTime.ONE_MINUTE, isQuickUnlockChosen = false), AppSettings(store).current.value)
        store.settings = changed
        assertEquals(changed, AppSettings(store).current.value)
    }

    @Test
    fun `changes are stored, and not made if this fails`() {
        val settings = AppSettings(store)
        store.fails = true
        assertFalse(settings.update { changed })
        assertEquals(Settings(), settings.current.value)
        store.fails = false
        assertTrue(settings.update { changed })
        assertEquals(changed, settings.current.value)
        assertEquals(changed, store.settings)
    }

    @Test
    fun `removing leads back to the default values`() = runTest {
        store.settings = changed
        val settings = AppSettings(store)
        store.fails = true
        assertFalse(settings.remove())
        assertEquals(changed, settings.current.value)
        store.fails = false
        assertTrue(settings.remove())
        assertEquals(Settings(), settings.current.value)
        assertNull(store.settings)
    }
}
