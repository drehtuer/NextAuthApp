package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.FolderOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateSettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("settings")
    private val store get() = PrivateSettingsStore(folder.root)

    @Test
    fun `saved settings are the same after a restart`() {
        assertNull(store.load())
        for (lockTime in LockTime.entries) {
            for (isChosen in listOf(true, false)) {
                val settings = Settings(lockTime, isChosen)
                assertTrue(store.save(settings))
                assertEquals(settings, store.load())
            }
        }
        for (entries in EntryOrder.entries) {
            for (folders in FolderOrder.entries) {
                for ((isEntry, isFolder) in listOf(true to false, false to true)) {
                    val settings = Settings(sortOrder = SortOrder(entries, isEntry, folders, isFolder))
                    assertTrue(store.save(settings))
                    assertEquals(settings, store.load())
                }
            }
        }
        assertTrue(store.delete())
        assertEquals(emptyList(), folder.root.list()?.toList())
    }

    @Test
    fun `settings from before there was a sort order are kept`() {
        val settings = Settings(LockTime.FIVE_MINUTES, isQuickUnlockChosen = true)
        store.save(settings)
        file.writeBytes(file.readBytes().copyOf(SIZE_WITHOUT_SORT_ORDER + LockTime.FIVE_MINUTES.name.length))
        assertEquals(settings, store.load())
    }

    @Test
    fun `damaged settings are not read`() {
        store.save(Settings())
        val bytes = file.readBytes()
        for (size in bytes.indices - (SIZE_WITHOUT_SORT_ORDER + LockTime.DEFAULT.name.length)) {
            file.writeBytes(bytes.copyOf(size))
            assertNull(store.load(), "$size bytes")
        }
        for ((name, unknown) in mapOf("ONE_MINUTE" to "TWO_MINUTE", "PROVIDER" to "PROVIDED", "NAME" to "SAME")) {
            file.writeText(bytes.decodeToString().replace(name, unknown))
            assertNull(store.load(), name)
        }
    }

    private companion object {
        /** The version, the length of the lock time's name, and whether quick unlock was chosen. */
        const val SIZE_WITHOUT_SORT_ORDER = 4
    }
}
