package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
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

    @Test
    fun `the key is never derived twice at the same time`() = runTest {
        var running = 0
        val counting = object : VaultCodec {
            override fun decode(file: ByteArray, hash: PassphraseHash) = alone { codec.decode(file, hash) }

            override fun encode(vault: Vault, hash: PassphraseHash) = alone { codec.encode(vault, hash) }

            private fun <T> alone(block: () -> T): T {
                assertEquals(1, ++running)
                return block().also { running-- }
            }
        }
        val store = store(counting)
        store.save(first, hash)
        val start = CompletableDeferred<Unit>()
        val calls = List(4) { number ->
            async {
                start.await()
                if (number % 2 == 0) store.open(hash) else store.save(second, hash)
            }
        }
        start.complete(Unit)
        calls.awaitAll()
        assertEquals(DecodeResult.Opened(second), store.open(hash))
    }

    private suspend fun TestScope.assertFails(problem: DecodeProblem, hash: PassphraseHash = this@VaultStoreTest.hash) =
        assertEquals(DecodeResult.Failed(problem), store().open(hash))
}
