package de.drehtuer.nextauth

import android.content.Context
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.keystore.KeystoreFingerprintKey
import de.drehtuer.nextauth.keystore.KeystorePinKey
import de.drehtuer.nextauth.keystore.PhoneQuickUnlockKeys
import de.drehtuer.nextauth.keystore.systemFingerprintPrompt
import de.drehtuer.nextauth.storage.PrivateAccessStore
import de.drehtuer.nextauth.storage.PrivateSyncStore
import de.drehtuer.nextauth.storage.PrivateVaultFiles
import de.drehtuer.nextauth.ui.AppModel
import de.drehtuer.nextauth.vault.KdbxVaultCodec
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope

/** Creates and holds the objects that exist once in the process. */
class AppObjects(
    context: Context,
    quickUnlockKeys: QuickUnlockKeys =
        PhoneQuickUnlockKeys(KeystorePinKey(), KeystoreFingerprintKey(), systemFingerprintPrompt(context)),
) {
    /** For what goes on without a screen. It is never cancelled. */
    val scope: CoroutineScope = MainScope()

    private val files = PrivateVaultFiles(context.filesDir)
    private val syncRecords = SyncRecords(PrivateSyncStore(context.filesDir))
    private val access = VaultAccess(PrivateAccessStore(context.filesDir), quickUnlockKeys)
    private val store =
        VaultStore(KdbxVaultCodec(), files, Dispatchers.IO, beforeRestore = syncRecords::forgetVersion)
    private val lock = LockController(
        store,
        VaultOpener(store, access, syncRecords),
        LockState.start(files.exists(), access.quickUnlock()),
        now = Clock.System::now,
    )

    val app = AppModel(lock, scope)
}
