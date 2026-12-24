package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.settings.FakeSettingsStore
import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Everything around the lock as on a phone, with the storage and the keys in memory. */
class FakePhone {
    val codec = FakeVaultCodec()
    val files = FakeVaultFiles()
    val keys = FakeQuickUnlockKeys()
    val accessStore = FakeAccessStore()
    val syncStore = FakeSyncStore()
    val settingsStore = FakeSettingsStore()
    var fingerprint = FingerprintSupport.AVAILABLE

    /** Runs what accesses the storage, for the next [Process]. By default, nothing has to wait for it. */
    var dispatcher: CoroutineDispatcher = Dispatchers.Unconfined

    /** What belongs to the process. A new one is like the app after a restart. */
    inner class Process {
        val settings = AppSettings(settingsStore)
        val store = VaultStore(codec, files, dispatcher)
        val access = VaultAccess(accessStore, keys)
        private val records = SyncRecords(syncStore)
        val serverCopy = ServerCopyCheck(store, records, dispatcher)
        val lock = LockController(
            store,
            VaultOpener(store, access, records),
            access,
            VaultRemoval(store, access, listOf(settings, RemovableData(syncStore::delete))),
            hasVault = files.exists(),
            now = { TEST_TIME },
        )
        val unlockAgain = UnlockAgain(lock, access)
        val quickUnlock = QuickUnlockSetup(lock, settings, fingerprint = { fingerprint })
    }

    /** Puts [vault] on the phone, which opens with [passphrase]. */
    fun store(vault: Vault, passphrase: String) {
        files.vault = codec.encode(vault, PassphraseHash.of(passphrase))
    }

    /** The vault on the phone, which has to open with [passphrase]. */
    fun storedVault(passphrase: String): Vault {
        val result = codec.decode(checkNotNull(files.vault), PassphraseHash.of(passphrase))
        return (result as DecodeResult.Opened).vault
    }
}
