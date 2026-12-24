package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.PassphraseHash
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class VaultAccessTest {
    private val store = FakeAccessStore()
    private val keys = FakeQuickUnlockKeys()
    private val hash = PassphraseHash.of("the passphrase")
    private val otherHash = PassphraseHash.of("another passphrase")
    private val pin = QuickUnlockInput.Pin("123456")
    private val wrongPin = QuickUnlockInput.Pin("654321")
    private val fingerprint = QuickUnlockInput.Fingerprint

    /** A new one for each step, as after a restart of the app. */
    private val access get() = VaultAccess(store, keys)

    @Test
    fun `without stored data only the passphrase unlocks`() = runTest {
        assertEquals(QuickUnlock(QuickUnlockMethod.NONE), access.quickUnlock())
        assertEquals(AccessResult.PassphraseNeeded, access.unlock(pin))
        assertEquals(AccessResult.PassphraseNeeded, access.unlock(fingerprint))
        assertTrue(access.vaultOpened(hash))
        assertNull(store.data)
    }

    @Test
    fun `the chosen method unlocks and the other does not`() = runTest {
        for ((chosen, other) in listOf(pin to fingerprint, fingerprint to pin)) {
            assertEquals(null, access.choose(chosen, hash))
            assertEquals(QuickUnlock(chosen.method), access.quickUnlock())
            assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(chosen))
            assertEquals(AccessResult.PassphraseNeeded, access.unlock(other))
            assertEquals(setOf(chosen.method), keys.methods)
        }
    }

    @Test
    fun `without quick unlock nothing is stored and no key remains`() = runTest {
        access.choose(pin, hash)
        assertEquals(null, access.choose(null, hash))
        assertEquals(QuickUnlock(QuickUnlockMethod.NONE), access.quickUnlock())
        assertNull(store.data)
        assertEquals(emptySet(), keys.methods)
    }

    @Test
    fun `if the new method cannot be set up, the old one stays`() = runTest {
        access.choose(pin, hash)
        keys.failure = KeyFailure.CANCELLED
        assertEquals(KeyFailure.CANCELLED, access.choose(fingerprint, hash))
        keys.failure = null
        store.fails = true
        assertEquals(KeyFailure.NOT_AVAILABLE, access.choose(fingerprint, hash))
        assertEquals(KeyFailure.NOT_AVAILABLE, access.choose(null, hash))
        assertEquals(AccessResult.PassphraseNeeded, access.unlock(fingerprint))
        store.fails = false
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
    }

    @Test
    fun `a new PIN replaces the old one`() = runTest {
        access.choose(pin, hash)
        access.choose(wrongPin, hash)
        assertEquals(AccessResult.PinRejected(4), access.unlock(pin))
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(wrongPin))
    }

    @Test
    fun `wrong PINs are counted across restarts, and the right one resets the count`() = runTest {
        access.choose(pin, hash)
        for (remaining in 4 downTo 2) {
            assertEquals(AccessResult.PinRejected(remaining), access.unlock(wrongPin))
            assertEquals(QuickUnlock(QuickUnlockMethod.PIN, remaining), access.quickUnlock())
        }
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
        assertEquals(QuickUnlock(QuickUnlockMethod.PIN, 5), access.quickUnlock())
    }

    @Test
    fun `the fifth wrong PIN deletes the stored hash, and the same PIN works again after the passphrase`() = runTest {
        access.choose(pin, hash)
        val results = List(5) { access.unlock(wrongPin) }
        assertEquals(AccessResult.PinRejected(0), results.last())
        assertBlocked()
        assertEquals(AccessResult.PassphraseNeeded, access.unlock(pin))

        assertTrue(access.vaultOpened(hash))
        assertEquals(QuickUnlock(QuickUnlockMethod.PIN, 5), access.quickUnlock())
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
    }

    @Test
    fun `ending the app during the check gains no attempt`() = runTest {
        access.choose(pin, hash)
        keys.beforeUnwrap = { throw Interruption() }
        for (remaining in 4 downTo 1) {
            assertFailsWith<Interruption> { access.unlock(wrongPin) }
            assertEquals(remaining, access.quickUnlock().remainingAttempts)
        }
        assertFailsWith<Interruption> { access.unlock(pin) }
        assertBlocked()
    }

    @Test
    fun `the last attempt can still be right`() = runTest {
        access.choose(pin, hash)
        repeat(4) { access.unlock(wrongPin) }
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(pin))
        assertEquals(QuickUnlock(QuickUnlockMethod.PIN, 5), access.quickUnlock())
    }

    /** With real threads, because two attempts on a single one cannot read the same count. */
    @Test
    fun `parallel attempts are counted one by one`() = runTest {
        access.choose(pin, hash)
        val access = VaultAccess(SlowStore(store), keys)
        val results = List(7) { async(Dispatchers.IO) { access.unlock(wrongPin) } }.awaitAll()
        val expected = List(5) { AccessResult.PinRejected(4 - it) } + List(2) { AccessResult.PassphraseNeeded }
        assertEquals(expected.groupingBy { it }.eachCount(), results.groupingBy { it }.eachCount())
    }

    @Test
    fun `a PIN is not checked if the attempt cannot be stored`() = runTest {
        access.choose(pin, hash)
        store.fails = true
        keys.beforeUnwrap = { error("must not be checked") }
        assertEquals(AccessResult.NotAvailable, access.unlock(pin))
    }

    @Test
    fun `if the Keystore fails, this is no wrong PIN`() = runTest {
        access.choose(pin, hash)
        for ((failure, result) in listOf(
            KeyFailure.NOT_AVAILABLE to AccessResult.NotAvailable,
            KeyFailure.CANCELLED to AccessResult.Cancelled,
        )) {
            keys.failure = failure
            assertEquals(result, access.unlock(pin))
            assertEquals(5, access.quickUnlock().remainingAttempts)
        }
    }

    @Test
    fun `a rejected or cancelled fingerprint is not counted`() = runTest {
        access.choose(fingerprint, hash)
        for ((failure, result) in listOf(
            KeyFailure.REJECTED to AccessResult.FingerprintRejected,
            KeyFailure.CANCELLED to AccessResult.Cancelled,
            KeyFailure.NOT_AVAILABLE to AccessResult.NotAvailable,
        )) {
            keys.failure = failure
            repeat(6) { assertEquals(result, access.unlock(fingerprint)) }
        }
        keys.failure = null
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(fingerprint))
    }

    @Test
    fun `after a biometric was added, the fingerprint works only after it was set up again`() = runTest {
        access.choose(fingerprint, hash)
        keys.failure = KeyFailure.BIOMETRIC_CHANGED
        assertEquals(AccessResult.BiometricChanged, access.unlock(fingerprint))
        keys.failure = null

        val blocked = QuickUnlock(QuickUnlockMethod.FINGERPRINT, passphraseReason = PassphraseReason.NEW_BIOMETRIC)
        assertEquals(blocked, access.quickUnlock())
        assertEquals(AccessResult.PassphraseNeeded, access.unlock(fingerprint))
        access.vaultOpened(hash)
        assertEquals(blocked, access.quickUnlock())

        access.choose(fingerprint, hash)
        assertEquals(AccessResult.Accepted(listOf(hash)), access.unlock(fingerprint))
    }

    @Test
    fun `each setup has its own access key`() = runTest {
        access.choose(pin, hash)
        val before = store.data?.secrets
        access.choose(pin, hash)
        assertNotEquals(before, store.data?.secrets)
    }

    @Test
    fun `if another passphrase opened the vault, quick unlock has to be set up again`() = runTest {
        access.choose(pin, hash)
        assertTrue(access.vaultOpened(otherHash))
        assertEquals(QuickUnlock(QuickUnlockMethod.NONE), access.quickUnlock())
        assertEquals(emptySet(), keys.methods)
    }

    @Test
    fun `while the passphrase changes, quick unlock gives both hashes, and then only the one to keep`() = runTest {
        for (kept in listOf(hash, otherHash)) {
            access.choose(pin, hash)
            assertTrue(access.add(hash, otherHash))
            assertEquals(AccessResult.Accepted(listOf(hash, otherHash)), access.unlock(pin))
            access.keepOnly(kept)
            assertEquals(AccessResult.Accepted(listOf(kept)), access.unlock(pin))
        }
    }

    @Test
    fun `a change of the passphrase without data for it changes nothing`() = runTest {
        assertTrue(access.add(hash, otherHash))
        access.keepOnly(otherHash)
        assertNull(store.data)

        access.choose(pin, hash)
        val before = store.data
        val stranger = PassphraseHash.of("a third passphrase")
        assertTrue(access.add(stranger, otherHash))
        access.keepOnly(stranger)
        assertEquals(before, store.data)

        store.fails = true
        assertFalse(access.add(hash, otherHash))
    }

    @Test
    fun `damaged data unlocks nothing`() = runTest {
        access.choose(pin, hash)
        val good = checkNotNull(store.data)
        val stranger = FakeAccessStore().also { VaultAccess(it, FakeQuickUnlockKeys()).choose(pin, hash) }
        store.data = good.copy(secrets = checkNotNull(stranger.data).secrets)
        assertEquals(AccessResult.NotAvailable, access.unlock(pin))
    }

    @Test
    fun `the text forms contain no secret`() {
        assertEquals("Pin(hidden)", pin.toString())
        assertEquals("Accepted(hashes=[PassphraseHash(hidden)])", AccessResult.Accepted(listOf(hash)).toString())
    }

    private fun assertBlocked() {
        val blocked = QuickUnlock(QuickUnlockMethod.PIN, 0, PassphraseReason.TOO_MANY_ATTEMPTS)
        assertEquals(blocked, access.quickUnlock())
        assertTrue(checkNotNull(store.data).secrets.all { it.hash == null })
    }

    private class Interruption : Error()

    /** Gives another attempt the time to read the same data, before the one that has read it saves a change. */
    private class SlowStore(private val store: AccessStore) : AccessStore by store {
        override fun load(): AccessData? = store.load().also { Thread.sleep(WAIT_MILLIS) }
    }

    private companion object {
        const val WAIT_MILLIS = 50L
    }
}
