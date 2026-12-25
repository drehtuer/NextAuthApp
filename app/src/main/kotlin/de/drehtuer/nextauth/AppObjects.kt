package de.drehtuer.nextauth

import android.content.Context
import android.os.SystemClock
import de.drehtuer.nextauth.domain.lock.AutoLock
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.QuickUnlockKeys
import de.drehtuer.nextauth.domain.lock.QuickUnlockSetup
import de.drehtuer.nextauth.domain.lock.RemovableData
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.domain.lock.VaultAccess
import de.drehtuer.nextauth.domain.lock.VaultOpener
import de.drehtuer.nextauth.domain.lock.VaultRemoval
import de.drehtuer.nextauth.domain.nextcloud.Nextcloud
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.sync.Logins
import de.drehtuer.nextauth.domain.sync.NextcloudParts
import de.drehtuer.nextauth.domain.sync.PhoneStorage
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.domain.sync.Surroundings
import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.keystore.KeystoreFingerprintKey
import de.drehtuer.nextauth.keystore.KeystorePinKey
import de.drehtuer.nextauth.keystore.KeystoreSecretCipher
import de.drehtuer.nextauth.keystore.PhoneQuickUnlockKeys
import de.drehtuer.nextauth.keystore.SecretCipher
import de.drehtuer.nextauth.keystore.fingerprintSupport
import de.drehtuer.nextauth.keystore.systemFingerprintPrompt
import de.drehtuer.nextauth.nextcloud.OkHttpNextcloud
import de.drehtuer.nextauth.qr.ZxingQrCodes
import de.drehtuer.nextauth.storage.PrivateAccessStore
import de.drehtuer.nextauth.storage.PrivateCredentialStore
import de.drehtuer.nextauth.storage.PrivateSettingsStore
import de.drehtuer.nextauth.storage.PrivateSyncStore
import de.drehtuer.nextauth.storage.PrivateVaultFiles
import de.drehtuer.nextauth.ui.AppModel
import de.drehtuer.nextauth.ui.AppServices
import de.drehtuer.nextauth.ui.left
import de.drehtuer.nextauth.vault.KdbxVaultCodec
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope

/** Creates and holds the objects that exist once in the process. */
class AppObjects(
    context: Context,
    quickUnlockKeys: QuickUnlockKeys =
        PhoneQuickUnlockKeys(KeystorePinKey(), KeystoreFingerprintKey(), systemFingerprintPrompt(context)),
    credentialCipher: SecretCipher = KeystoreSecretCipher(),
    nextcloud: Nextcloud = OkHttpNextcloud(),
) {
    /** For what goes on without a screen. It is never cancelled. */
    val scope: CoroutineScope = MainScope()

    val qrCodes: QrCodes = ZxingQrCodes()

    private val files = PrivateVaultFiles(context.filesDir)
    private val syncStore = PrivateSyncStore(context.filesDir)
    private val syncRecords = SyncRecords(syncStore)
    private val access = VaultAccess(PrivateAccessStore(context.filesDir), quickUnlockKeys)
    private val store =
        VaultStore(KdbxVaultCodec(), files, Dispatchers.IO, beforeRestore = syncRecords::forgetVersion)
    private val opener = VaultOpener(store, access, syncRecords)
    private val nextcloudParts = NextcloudParts(
        PhoneStorage(
            files,
            store,
            opener,
            syncStore,
            PrivateCredentialStore(context.filesDir, credentialCipher),
        ),
        syncRecords,
        nextcloud,
        Surroundings(scope, Dispatchers.IO, Clock.System::now, TimeSource.Monotonic),
    )
    private val settings = AppSettings(PrivateSettingsStore(context.filesDir))
    private val lock = LockController(
        store,
        opener,
        access,
        VaultRemoval(store, access, listOf(settings, RemovableData(nextcloudParts.connection::disconnect))),
        hasVault = files.exists(),
        now = Clock.System::now,
    )

    private val autoLock = AutoLock(lock, settings, scope) { SystemClock.elapsedRealtime().milliseconds }

    /** The login in progress, which needs to know when the app is in focus. */
    val logins: Logins = nextcloudParts.follow(lock)
    val app = AppModel(
        AppServices(
            lock,
            QuickUnlockSetup(lock, settings) { fingerprintSupport(context) },
            ServerCopyCheck(store, syncRecords, Dispatchers.IO),
            UnlockAgain(lock, access),
            qrCodes,
            settings,
            nextcloudParts.sync,
            nextcloudParts.connection,
            logins,
            store::file,
            now = Clock.System::now,
        ),
        scope,
    )

    val windows = VisibleWindows(
        onReturned = autoLock::appReturned,
        onLeft = {
            app.left()
            autoLock.appLeft()
        },
    )
}
