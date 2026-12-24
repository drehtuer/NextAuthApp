package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.settings.Settings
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
        assertTrue(store.delete())
        assertEquals(emptyList(), folder.root.list()?.toList())
    }

    @Test
    fun `damaged settings are not read`() {
        store.save(Settings())
        val bytes = file.readBytes()
        for (size in bytes.indices) {
            file.writeBytes(bytes.copyOf(size))
            assertNull(store.load(), "$size bytes")
        }
        file.writeText(bytes.decodeToString().replace("ONE_MINUTE", "TWO_MINUTE"))
        assertNull(store.load())
    }
}
