package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.lock.FakeAccessStore
import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.OpenResult
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.nextcloud.FakeVaultRemote
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultCodec
import de.drehtuer.nextauth.domain.vault.VaultFiles
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.testEntry
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.testTimeSource

/** A phone that is connected with [remote]. What it has stored survives [open], like the end of the app. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SyncTestDevice(
    private val scope: TestScope,
    private val codec: VaultCodec,
    private val remote: FakeVaultRemote,
    var hash: PassphraseHash,
) {
    val files = FakeVaultFiles()
    val syncStore = FakeSyncStore(SyncData(RemotePath.DEFAULT))
    val records = SyncRecords(syncStore)
    var isSignedIn = true

    /** Stands between the app and its files, to interrupt it. */
    var filesOfApp: VaultFiles = files
    var syncStoreOfApp: SyncStore = syncStore

    lateinit var session: VaultSession
        private set
    lateinit var engine: SyncEngine
        private set

    private lateinit var serverCopy: ServerCopyCheck

    /** Starts the app and unlocks it. */
    suspend fun open() {
        val dispatcher = StandardTestDispatcher(scope.testScheduler)
        val syncRecords = SyncRecords(syncStoreOfApp)
        val store = VaultStore(codec, filesOfApp, dispatcher, syncRecords::forgetVersion)
        val opener = VaultOpener(store, VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys()), syncRecords)
        session = (opener.open(hash) as OpenResult.Opened).session
        serverCopy = ServerCopyCheck(store, syncRecords, dispatcher)
        engine = SyncEngine(
            { remote.takeIf { isSignedIn } },
            syncRecords,
            { TEST_TIME },
            scope.testTimeSource,
            dispatcher,
        )
    }

    suspend fun create(vault: Vault) {
        files.vault = codec.encode(vault, hash)
        open()
    }

    suspend fun sync(request: SyncRequest = SyncRequest()): SyncOutcome = engine.synchronise(session, request)

    suspend fun hasUnsentChanges(): Boolean = serverCopy.check() == ServerCopy.OUTDATED

    suspend fun add(provider: String) {
        val result = session.change { it.copy(entries = it.entries + testEntry(provider, it.topLevel.id)) }
        assertEquals(ChangeResult.SAVED, result)
    }

    suspend fun changePassphrase(newHash: PassphraseHash) {
        assertEquals(ChangeResult.SAVED, session.changePassphrase(hash, newHash))
        hash = newHash
    }

    fun providers(): Set<String> = checkNotNull(session.vault.value).providers()
}

internal fun Vault.providers(): Set<String> = entries.map { it.content.provider }.toSet()
