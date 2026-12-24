package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.lock.AccessData
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.PassphraseSecret
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateAccessStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("access")
    private val store get() = PrivateAccessStore(folder.root)

    private val data = AccessData(
        method = QuickUnlockMethod.PIN,
        wrappedKey = Ciphertext(byteArrayOf(1, 2, 3)),
        secrets = listOf(
            PassphraseSecret(Ciphertext(byteArrayOf(4)), Ciphertext(byteArrayOf(5, 6))),
            PassphraseSecret(Ciphertext(byteArrayOf(7)), hash = null),
        ),
        failedAttempts = 3,
    )

    @Test
    fun `saved data is the same after a restart`() {
        val others = listOf(
            data.copy(method = QuickUnlockMethod.FINGERPRINT, wrappedKey = null),
            data.copy(secrets = emptyList(), failedAttempts = 0),
        )
        for (data in others + data) {
            assertTrue(store.save(data))
            assertEquals(data, store.load())
        }
        assertEquals(listOf("access"), folder.root.list()?.toList())
    }

    @Test
    fun `deleting leaves nothing`() {
        assertNull(store.load())
        store.save(data)
        folder.root.resolve("access.new").writeText("rest")
        assertTrue(store.delete())
        assertNull(store.load())
        assertEquals(emptyList(), folder.root.list()?.toList())
    }

    @Test
    fun `incomplete data is not read`() {
        store.save(data)
        val bytes = file.readBytes()
        for (size in bytes.indices) {
            file.writeBytes(bytes.copyOf(size))
            assertNull(store.load(), "$size bytes")
        }
    }

    @Test
    fun `changed data is read or rejected, but ends nothing`() {
        store.save(data)
        val bytes = file.readBytes()
        for (index in bytes.indices) {
            for (value in listOf(-1, 0, 127)) {
                file.writeBytes(bytes.copyOf().also { it[index] = value.toByte() })
                store.load()
            }
        }
        for (index in listOf(0, 3)) {
            file.writeBytes(bytes.copyOf().also { it[index] = 9 })
            assertNull(store.load(), "byte $index")
        }
    }

    @Test
    fun `a negative count and a secret without its key are rejected`() {
        store.save(data.copy(failedAttempts = -1))
        assertNull(store.load())
        store.save(data.copy(secrets = listOf(PassphraseSecret(Ciphertext(ByteArray(0)), hash = null))))
        assertNull(store.load())
    }

    @Test
    fun `a failure is reported and keeps the data from before`() {
        store.save(data)
        val failing = object : FileOperations by StorageOperations {
            override fun rename(from: File, to: File) = throw IOException()

            override fun delete(file: File) = throw IOException()
        }
        assertFalse(PrivateAccessStore(folder.root, failing).save(data.copy(failedAttempts = 0)))
        assertFalse(PrivateAccessStore(folder.root, failing).delete())
        assertEquals(data, store.load())
    }

    @Test
    fun `the count of wrong PINs survives restarts`() = runTest {
        val keys = FakeQuickUnlockKeys()
        val hash = PassphraseHash.of("the passphrase")
        val pin = QuickUnlockInput.Pin("123456")
        VaultAccess(store, keys).choose(pin, hash)
        val results = List(5) { VaultAccess(store, keys).unlock(QuickUnlockInput.Pin("654321")) }
        assertEquals(List(5) { AccessResult.PinRejected(4 - it) }, results)

        assertEquals(AccessResult.PassphraseNeeded, VaultAccess(store, keys).unlock(pin))
        VaultAccess(store, keys).vaultOpened(hash)
        assertEquals(AccessResult.Accepted(listOf(hash)), VaultAccess(store, keys).unlock(pin))
    }
}
