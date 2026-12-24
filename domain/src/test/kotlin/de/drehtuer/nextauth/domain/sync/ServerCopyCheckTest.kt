package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.FakePhone
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ServerCopyCheckTest {
    private val phone = FakePhone().apply { store(testVault(), "the passphrase") }
    private val check = phone.Process().serverCopy

    @Test
    fun `tells whether Nextcloud has the vault of this phone`() = runTest {
        assertEquals(ServerCopy.NONE, check.check())
        val data = SyncData(checkNotNull(RemotePath.parse("auth.kdbx")))
        phone.syncStore.data = data
        assertEquals(ServerCopy.OUTDATED, check.check())
        phone.syncStore.data = data.copy(digest = FileDigest.of(checkNotNull(phone.files.vault)))
        assertEquals(ServerCopy.CURRENT, check.check())
        phone.store(testVault(), "the passphrase")
        assertEquals(ServerCopy.OUTDATED, check.check())
    }

    @Test
    fun `a vault that cannot be read is not taken for synchronised`() = runTest {
        phone.syncStore.data = SyncData(checkNotNull(RemotePath.parse("auth.kdbx")))
        phone.files.vault = null
        assertEquals(ServerCopy.OUTDATED, check.check())
    }
}
