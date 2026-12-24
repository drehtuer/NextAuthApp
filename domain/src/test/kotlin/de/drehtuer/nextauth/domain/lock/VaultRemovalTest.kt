package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class VaultRemovalTest {
    private val files = FakeVaultFiles()
    private val accessStore = FakeAccessStore()
    private val keys = FakeQuickUnlockKeys()
    private val access = VaultAccess(accessStore, keys)
    private val hash = PassphraseHash.of("the passphrase")

    private fun TestScope.store() = VaultStore(FakeVaultCodec(), files, StandardTestDispatcher(testScheduler))

    private suspend fun TestScope.fill() {
        store().save(testVault(), hash)
        store().save(testVault(), hash)
        access.choose(QuickUnlockInput.Fingerprint, hash)
        // A key that was left over from a cancelled setup.
        keys.wrap(randomSecret(), QuickUnlockInput.Pin("123456"))
    }

    @Test
    fun `nothing of the vault remains`() = runTest {
        fill()
        var otherData = 2
        val others = List(2) { RemovableData { true.also { otherData-- } } }
        assertTrue(VaultRemoval(store(), access, others).remove())
        assertFalse(files.exists())
        assertNull(accessStore.data)
        assertEquals(emptySet(), keys.methods)
        assertEquals(0, otherData)
        assertEquals(LockState.NoVault, LockState.start(files.exists(), access.quickUnlock()))
    }

    @Test
    fun `the vault stays if something else cannot be removed`() = runTest {
        fill()
        assertFalse(VaultRemoval(store(), access, listOf(RemovableData { false })).remove())
        assertTrue(files.exists())
        assertNotNull(accessStore.data)

        accessStore.fails = true
        assertFalse(VaultRemoval(store(), access, emptyList()).remove())
        assertTrue(files.exists())
        assertEquals(setOf(QuickUnlockMethod.FINGERPRINT, QuickUnlockMethod.PIN), keys.methods)
    }

    @Test
    fun `the removal can be repeated`() = runTest {
        fill()
        repeat(2) { assertTrue(VaultRemoval(store(), access, emptyList()).remove()) }
    }
}
