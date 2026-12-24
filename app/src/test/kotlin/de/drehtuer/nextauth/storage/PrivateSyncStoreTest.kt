package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.FileDigest
import de.drehtuer.nextauth.domain.sync.SyncData
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateSyncStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("sync")
    private val store get() = PrivateSyncStore(folder.root)

    private val data = SyncData(
        path = RemotePath(listOf("My files", "Schlüssel"), "auth.kdbx"),
        etag = "\"54f5dde9\"",
        digest = FileDigest.of(byteArrayOf(1)),
        lastSuccess = Instant.fromEpochSeconds(1_800_000_000, 123_456_789),
        previousHashes = listOf(Ciphertext(byteArrayOf(1, 2)), Ciphertext(byteArrayOf(3))),
    )

    @Test
    fun `saved data is the same after a restart`() {
        for (data in listOf(data, SyncData(RemotePath.DEFAULT))) {
            assertTrue(store.save(data))
            assertEquals(data, store.load())
        }
        assertEquals(listOf("sync"), folder.root.list()?.toList())
        assertTrue(store.delete())
        assertNull(store.load())
        assertEquals(emptyList(), folder.root.list()?.toList())
    }

    @Test
    fun `incomplete and damaged data is not read`() {
        store.save(data)
        val bytes = file.readBytes()
        for (size in bytes.indices) {
            file.writeBytes(bytes.copyOf(size))
            assertNull(store.load(), "$size bytes")
        }
        for (index in bytes.indices) {
            file.writeBytes(bytes.copyOf().also { it[index] = -1 })
            store.load()
        }
        store.save(data.copy(path = RemotePath(emptyList(), "")))
        assertNull(store.load())
        store.save(data.copy(previousHashes = listOf(Ciphertext(ByteArray(0)))))
        assertNull(store.load())
    }

    @Test
    fun `a failure is reported and keeps the data from before`() {
        store.save(data)
        val failing = object : FileOperations by StorageOperations {
            override fun rename(from: File, to: File) = throw IOException()
        }
        assertFalse(PrivateSyncStore(folder.root, failing).save(SyncData(RemotePath.DEFAULT)))
        assertEquals(data, store.load())
    }
}
