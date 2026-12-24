package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.FakeAccessStore
import de.drehtuer.nextauth.domain.lock.FakeQuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.sync.FakeSyncStore
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultCodec
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.ui.common.PickedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

const val PASSPHRASE = "correct horse battery"

/** The app as on a phone, but with everything in memory and without waiting. */
class TestPhone : Platform {
    val codec = FakeVaultCodec()
    val files = FakeVaultFiles()
    private val access = VaultAccess(FakeAccessStore(), FakeQuickUnlockKeys())
    private val store = VaultStore(codec, files, Dispatchers.Unconfined)
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    val lock by lazy {
        val opener = VaultOpener(store, access, SyncRecords(FakeSyncStore()))
        LockController(store, opener, LockState.start(files.exists(), access.quickUnlock()), now = { TEST_TIME })
    }
    val app by lazy { AppModel(lock, scope) }

    /** How often the user was asked to choose a file. */
    var picks = 0

    val screen get() = app.shown.value.screen

    inline fun <reified T : ScreenModel> model(): T = app.shown.value.model as T

    override fun pickVaultFile() {
        picks++
    }

    fun vaultFile(vault: Vault, passphrase: String = PASSPHRASE): PickedFile {
        val content = codec.encode(vault, PassphraseHash.of(passphrase))
        return PickedFile("backup.kdbx") { content }
    }

    /** The vault on the phone, which has to open with [passphrase]. */
    fun storedVault(passphrase: String = PASSPHRASE): Vault {
        val result = codec.decode(checkNotNull(files.vault), PassphraseHash.of(passphrase))
        return (result as DecodeResult.Opened).vault
    }
}
