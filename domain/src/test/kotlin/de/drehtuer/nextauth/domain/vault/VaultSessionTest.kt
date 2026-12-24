package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class VaultSessionTest {
    private val codec = FakeVaultCodec()
    private val files = FakeVaultFiles()
    private val hash = PassphraseHash.of("the old passphrase")
    private val newHash = PassphraseHash.of("the new passphrase")
    private val vault = testVault()

    private val records = object : PassphraseRecords {
        var hashes = listOf(hash)
        var fails = false

        override suspend fun add(currentHash: PassphraseHash, newHash: PassphraseHash): Boolean {
            if (!fails) hashes = listOf(currentHash, newHash)
            return !fails
        }

        override suspend fun keepOnly(hash: PassphraseHash) {
            hashes = listOf(hash)
        }
    }

    /** How often the vault was encoded, and what happens during it. */
    private var saves = 0
    private var duringSave: () -> Unit = {}

    private fun TestScope.session(): VaultSession {
        val observed = object : VaultCodec by codec {
            override fun encode(vault: Vault, hash: PassphraseHash): ByteArray {
                saves++
                duringSave()
                return codec.encode(vault, hash)
            }
        }
        val store = VaultStore(observed, files, StandardTestDispatcher(testScheduler))
        return VaultSession(vault, hash, store, records)
    }

    @Test
    fun `a change is saved and then visible`() = runTest {
        val session = session()
        assertEquals(vault, session.vault.value)
        duringSave = { assertEquals(vault, session.vault.value) }
        assertEquals(ChangeResult.SAVED, session.change { it.withEntry("New") })
        assertEquals(session.vault.value, savedVault())
        assertTrue("New" in savedVault().providers())
    }

    @Test
    fun `concurrent changes are all kept`() = runTest {
        val session = session()
        val names = List(20) { "Entry $it" }
        val results = names.map { name -> async { session.change { it.withEntry(name) } } }.awaitAll()
        assertEquals(setOf(ChangeResult.SAVED), results.toSet())
        assertTrue(savedVault().providers().containsAll(names))
        assertEquals(session.vault.value, savedVault())
    }

    @Test
    fun `a failed save changes nothing`() = runTest {
        val session = session()
        session.change { it.withEntry("Saved") }
        val before = session.vault.value
        for ((failure, result) in listOf(
            StoreResult.STORAGE_FULL to ChangeResult.STORAGE_FULL,
            StoreResult.FAILED to ChangeResult.FAILED,
        )) {
            files.failure = failure
            assertEquals(result, session.change { it.withEntry("Lost") })
            assertEquals(before, session.vault.value)
            assertEquals(before, savedVault())
        }
        files.failure = null
        session.change { it.withEntry("Later") }
        assertTrue("Lost" !in savedVault().providers() && "Later" in savedVault().providers())
    }

    @Test
    fun `a change that changes nothing is not saved`() = runTest {
        assertEquals(ChangeResult.SAVED, session().change { it.copy() })
        assertEquals(0, saves)
    }

    @Test
    fun `an edit that fails has no effect on the next one`() = runTest {
        val session = session()
        assertFailsWith<IllegalArgumentException> { session.change { it.copy(folders = emptyList()) } }
        assertEquals(vault, session.vault.value)
        assertEquals(ChangeResult.SAVED, session.change { it.withEntry("New") })
    }

    @Test
    fun `locking hides the vault at once and rejects changes`() = runTest {
        val session = session()
        session.lock()
        assertNull(session.vault.value)
        assertEquals(ChangeResult.LOCKED, session.change { error("must not run") })
        assertEquals(ChangeResult.LOCKED, session.changePassphrase(hash, newHash))
        session.lock()
    }

    @Test
    fun `a running save finishes when the app is locked, and stays hidden`() = runTest {
        val session = session()
        duringSave = { session.lock() }
        val running = async { session.change { it.withEntry("Running") } }
        val waiting = async { session.change { it.withEntry("Waiting") } }
        assertEquals(ChangeResult.SAVED, running.await())
        assertEquals(ChangeResult.LOCKED, waiting.await())
        assertNull(session.vault.value)
        assertTrue("Running" in savedVault().providers())
        assertTrue("Waiting" !in savedVault().providers())
    }

    @Test
    fun `a running change of the passphrase finishes when the app is locked`() = runTest {
        val session = session()
        duringSave = { session.lock() }
        assertEquals(ChangeResult.SAVED, session.changePassphrase(hash, newHash))
        assertNull(session.vault.value)
        assertEquals(vault, savedVault(newHash))
        assertEquals(ChangeResult.LOCKED, session.change { it.withEntry("After") })
    }

    @Test
    fun `leaving the screen does not cancel a change`() = runTest {
        val session = session()
        val start = CompletableDeferred<Unit>()
        val screen = launch {
            start.complete(Unit)
            session.change { it.withEntry("New") }
        }
        launch { session.change { it.withEntry("Other") } }
        start.await()
        assertEquals(0, saves)
        screen.cancelAndJoin()
        testScheduler.advanceUntilIdle()
        assertTrue(savedVault().providers().containsAll(listOf("New", "Other")))
        assertEquals(session.vault.value, savedVault())
    }

    @Test
    fun `the passphrase is changed only with the current one`() = runTest {
        val session = session()
        session.change { it.withEntry("New") }
        assertEquals(ChangeResult.WRONG_PASSPHRASE, session.changePassphrase(newHash, newHash))
        assertEquals(1, saves)

        assertEquals(ChangeResult.SAVED, session.changePassphrase(hash, newHash))
        assertEquals(session.vault.value, savedVault(newHash))
        session.change { it.withEntry("After") }
        assertTrue("After" in savedVault(newHash).providers())
    }

    @Test
    fun `the stored data covers both passphrases while the vault is saved, and then only the right one`() = runTest {
        duringSave = { assertEquals(listOf(hash, newHash), records.hashes) }
        files.failure = StoreResult.FAILED
        session().changePassphrase(hash, newHash)
        assertEquals(listOf(hash), records.hashes)
        files.failure = null
        session().changePassphrase(hash, newHash)
        assertEquals(listOf(newHash), records.hashes)
    }

    @Test
    fun `the passphrase stays if the data for the new one cannot be stored`() = runTest {
        records.fails = true
        assertEquals(ChangeResult.FAILED, session().changePassphrase(hash, newHash))
        assertEquals(0, saves)
        assertEquals(listOf(hash), records.hashes)
    }

    @Test
    fun `if changing the passphrase fails, the old one stays in use`() = runTest {
        val session = session()
        session.change { it.withEntry("New") }
        files.failure = StoreResult.STORAGE_FULL
        assertEquals(ChangeResult.STORAGE_FULL, session.changePassphrase(hash, newHash))
        files.failure = null
        session.change { it.withEntry("After") }
        assertTrue("After" in savedVault(hash).providers())
    }

    private fun savedVault(hash: PassphraseHash = this.hash): Vault =
        (codec.decode(checkNotNull(files.vault), hash) as DecodeResult.Opened).vault

    private fun Vault.withEntry(provider: String) = copy(entries = entries + testEntry(provider, topLevel.id))

    private fun Vault.providers() = entries.map { it.content.provider }
}
