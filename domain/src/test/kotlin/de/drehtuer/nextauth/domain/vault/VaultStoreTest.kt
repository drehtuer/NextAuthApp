package de.drehtuer.nextauth.domain.vault

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class VaultStoreTest {
    private val codec = FakeVaultCodec()
    private val files = FakeVaultFiles()
    private val hash = PassphraseHash.of("the old passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")
    private val first = testVault()
    private val second = first.copy(entries = emptyList())

    private fun TestScope.store(codec: VaultCodec = this@VaultStoreTest.codec) =
        VaultStore(codec, files, StandardTestDispatcher(testScheduler))

    @Test
    fun `a saved vault can be opened`() = runTest {
        assertEquals(StoreResult.STORED, store().save(first, hash))
        assertEquals(DecodeResult.Opened(first), store().open(hash))
    }

    @Test
    fun `the reason is passed on when the vault cannot be opened`() = runTest {
        store().save(first, hash)
        assertFails(DecodeProblem.WRONG_PASSPHRASE, newHash)
        files.vault = "something else".encodeToByteArray()
        assertFails(DecodeProblem.UNKNOWN_FORMAT)
    }

    @Test
    fun `a file from the server is opened and saved as it is`() = runTest {
        val file = codec.encode(first, newHash)
        assertEquals(DecodeResult.Opened(first), store().decode(file, newHash))
        assertNull(store().file())
        store().save(second, hash)
        assertEquals(StoreResult.STORED, store().save(file))
        assertContentEquals(file, store().file())
        assertEquals(DecodeResult.Opened(second), codec.decode(checkNotNull(files.previous), hash))
    }

    @Test
    fun `the previous copy becomes the vault only after what has to happen before`() = runTest {
        store().save(first, hash)
        store().save(second, hash)
        val damaged = "FAKE 0".encodeToByteArray()
        files.vault = damaged
        var isAllowed = false
        val store = VaultStore(codec, files, StandardTestDispatcher(testScheduler)) {
            assertContentEquals(damaged, files.vault)
            isAllowed
        }
        store.open(hash)
        assertNull(store.file())
        assertEquals(StoreResult.FAILED, store.save(second, hash))
        assertContentEquals(damaged, files.vault)
        isAllowed = true
        assertContentEquals(files.previous, store.file())
        isAllowed = false
        assertEquals(StoreResult.STORED, store.save(second, hash))
    }

    @Test
    fun `after deleting, a new vault does not wait for the previous copy to be restored`() = runTest {
        store().save(first, hash)
        files.previous = files.vault
        files.vault = null
        val store = VaultStore(codec, files, StandardTestDispatcher(testScheduler)) { false }
        store.open(hash)
        assertEquals(StoreResult.FAILED, store.save(second, newHash))
        store.delete()
        assertEquals(StoreResult.STORED, store.save(second, newHash))
    }

    @Test
    fun `without a readable file the vault is damaged`() = runTest {
        assertFails(DecodeProblem.DAMAGED)
    }

    @Test
    fun `the previous copy is opened if the vault is damaged or missing`() = runTest {
        for (vault in listOf("FAKE 0".encodeToByteArray(), "rest".encodeToByteArray(), ByteArray(0), null)) {
            store().save(first, hash)
            store().save(second, hash)
            files.vault = vault
            assertEquals(DecodeResult.Opened(first), store().open(hash))
            assertFails(DecodeProblem.WRONG_PASSPHRASE, newHash)
        }
    }

    @Test
    fun `the previous copy is not opened if only the passphrase is wrong`() = runTest {
        store().save(first, hash)
        store().save(second, newHash)
        assertFails(DecodeProblem.WRONG_PASSPHRASE, hash)
    }

    @Test
    fun `if both files are damaged, the reason of the vault counts`() = runTest {
        files.vault = "something else".encodeToByteArray()
        files.previous = "FAKE".encodeToByteArray()
        assertFails(DecodeProblem.UNKNOWN_FORMAT)
    }

    @Test
    fun `an opened previous copy is restored before the next save, so that the damaged vault does not replace it`() =
        runTest {
            store().save(first, hash)
            files.previous = files.vault
            files.vault = "FAKE".encodeToByteArray()
            val good = files.previous
            val store = store()
            store.open(hash)

            files.failure = StoreResult.STORAGE_FULL
            assertEquals(StoreResult.STORAGE_FULL, store.save(second, hash))
            assertContentEquals(good, files.previous)

            files.failure = null
            assertEquals(StoreResult.STORED, store.save(second, hash))
            assertContentEquals(good, files.previous)
            store.save(first, hash)
            assertEquals(DecodeResult.Opened(second), codec.decode(checkNotNull(files.previous), hash))
        }

    @Test
    fun `after changing the passphrase, only the new one opens a file on the phone`() = runTest {
        store().save(first, hash)
        store().save(second, hash)
        assertEquals(StoreResult.STORED, store().changePassphrase(second, newHash))
        assertEquals(DecodeResult.Opened(second), store().open(newHash))
        assertFails(DecodeProblem.WRONG_PASSPHRASE, hash)
        assertNull(files.previous)
    }

    @Test
    fun `if changing the passphrase fails, the old one still opens the vault`() = runTest {
        store().save(first, hash)
        store().save(second, hash)
        files.failure = StoreResult.FAILED
        assertEquals(StoreResult.FAILED, store().changePassphrase(second, newHash))
        assertEquals(DecodeResult.Opened(second), store().open(hash))
        assertEquals(DecodeResult.Opened(first), codec.decode(checkNotNull(files.previous), hash))
    }

    /** With real threads, because calls on the single thread of the test scheduler can never overlap. */
    @Test
    fun `the key is never derived twice at the same time`() = runTest {
        val running = AtomicInteger()
        val secondCall = CountDownLatch(1)
        val overlaps = AtomicInteger()
        val waiting = object : VaultCodec {
            override fun decode(file: ByteArray, hash: PassphraseHash) = wait { codec.decode(file, hash) }

            override fun encode(vault: Vault, hash: PassphraseHash) = wait { codec.encode(vault, hash) }

            /** Gives another call the time to start before this one ends. */
            private fun <T> wait(block: () -> T): T {
                if (running.incrementAndGet() > 1) secondCall.countDown()
                if (secondCall.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)) overlaps.incrementAndGet()
                return block().also { running.decrementAndGet() }
            }
        }
        val store = VaultStore(waiting, files, Dispatchers.IO)
        store.save(first, hash)
        List(4) { number ->
            async { if (number % 2 == 0) store.open(hash) else store.save(second, hash) }
        }.awaitAll()
        assertEquals(0, overlaps.get(), "Calls that ran at the same time")
        assertEquals(DecodeResult.Opened(second), store.open(hash))
    }

    private suspend fun TestScope.assertFails(problem: DecodeProblem, hash: PassphraseHash = this@VaultStoreTest.hash) =
        assertEquals(DecodeResult.Failed(problem), store().open(hash))

    private companion object {
        const val WAIT_MILLIS = 50L
    }
}
