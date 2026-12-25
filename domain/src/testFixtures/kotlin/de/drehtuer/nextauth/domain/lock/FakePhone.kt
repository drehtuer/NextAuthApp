package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.nextcloud.FakeCredentialStore
import de.drehtuer.nextauth.domain.nextcloud.FakeNextcloud
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.settings.FakeSettingsStore
import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.FileDigest
import de.drehtuer.nextauth.domain.sync.NextcloudParts
import de.drehtuer.nextauth.domain.sync.PhoneStorage
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.domain.sync.Surroundings
import de.drehtuer.nextauth.domain.sync.SyncData
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultStore
import kotlin.time.Duration.Companion.hours
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** Everything around the lock as on a phone, with the storage and the keys in memory. */
class FakePhone {
    val codec = FakeVaultCodec()
    val files = FakeVaultFiles()
    val keys = FakeQuickUnlockKeys()
    val accessStore = FakeAccessStore()
    val syncStore = FakeSyncStore()
    val credentials = FakeCredentialStore()
    val nextcloud = FakeNextcloud()
    val settingsStore = FakeSettingsStore()
    var fingerprint = FingerprintSupport.AVAILABLE

    /** The clock for synchronising. */
    var time = TEST_TIME

    /** Runs what accesses the storage, for the next [Process]. By default, nothing has to wait for it. */
    var dispatcher: CoroutineDispatcher = Dispatchers.Unconfined

    /** What belongs to the process. A new one is like the app after a restart. */
    inner class Process {
        val settings = AppSettings(settingsStore)
        val store = VaultStore(codec, files, dispatcher)
        val access = VaultAccess(accessStore, keys)
        private val records = SyncRecords(syncStore)
        val serverCopy = ServerCopyCheck(store, records, dispatcher)
        private val opener = VaultOpener(store, access, records)
        private val nextcloudParts = NextcloudParts(
            PhoneStorage(files, store, opener, syncStore, credentials),
            records,
            nextcloud,
            Surroundings(CoroutineScope(dispatcher), dispatcher, { time }, PassingTime()),
        )
        val sync = nextcloudParts.sync
        val connection = nextcloudParts.connection
        val lock = LockController(
            store,
            opener,
            access,
            VaultRemoval(store, access, listOf(settings, RemovableData(connection::disconnect))),
            hasVault = files.exists(),
            now = { TEST_TIME },
        )
        val logins = nextcloudParts.follow(lock)
        val unlockAgain = UnlockAgain(lock, access)
        val quickUnlock = QuickUnlockSetup(lock, settings, fingerprint = { fingerprint })
    }

    /** Connects the phone with the server, as it is after both had the vault on the phone at [TEST_TIME]. */
    fun connect() {
        credentials.account = TEST_ACCOUNT
        nextcloud.remote.put(files.vault)
        syncStore.data = files.vault?.let { file ->
            // Without the ETag, so that the first cycle finds out that the version is old enough to be replaced.
            SyncData(RemotePath.DEFAULT, etag = null, FileDigest.of(file), lastSuccess = TEST_TIME)
        }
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

/** So much time passes between any two looks at the clock that nothing has to wait. */
private class PassingTime : TimeSource {
    private val time = TestTimeSource()

    override fun markNow() = time.markNow().also { time += 1.hours }
}
