package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlockSetup
import de.drehtuer.nextauth.domain.lock.UnlockAgain
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.settings.AppSettings
import de.drehtuer.nextauth.domain.sync.LeftAccess
import de.drehtuer.nextauth.domain.sync.Logins
import de.drehtuer.nextauth.domain.sync.NextcloudConnection
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.domain.sync.SyncController
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.common.PickedTarget
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.lock.UnlockModel
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.navigation.after
import de.drehtuer.nextauth.ui.navigation.canGoBack
import de.drehtuer.nextauth.ui.scan.ImageReader
import de.drehtuer.nextauth.ui.scan.PickedImage
import de.drehtuer.nextauth.ui.scan.ScanModel
import de.drehtuer.nextauth.ui.settings.CopyOutcome
import de.drehtuer.nextauth.ui.settings.SettingsModel
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the screens need of the domain. */
// This only holds the parts, and names them at the only place that creates it.
@Suppress("LongParameterList")
class AppServices(
    val lock: LockController,
    val quickUnlock: QuickUnlockSetup,
    val serverCopy: ServerCopyCheck,
    val unlockAgain: UnlockAgain,
    val qrCodes: QrCodes,
    val settings: AppSettings,
    val sync: SyncController,
    val connection: NextcloudConnection,
    val logins: Logins,
    /** The encrypted vault as it is stored, or null if it cannot be read. */
    val vaultFile: suspend () -> ByteArray?,
    val now: () -> Instant,
)

/**
 * Holds the current screen, and follows the lock. It belongs to the process, so that turning the phone keeps the screen
 * with its input. Nothing of it is written to the storage. All functions are for the main thread, on which [scope] runs
 * as well.
 */
class AppModel(private val services: AppServices, private val scope: CoroutineScope) {
    private val models = ScreenModels(
        services,
        scope,
        onFinished = { dispatch(NavigationEvent.Finished) },
        onExport = { dispatch(NavigationEvent.Open(Screen.GoogleImport)) },
    )
    private val current =
        MutableStateFlow(models.show(Screen.start(hasVault = services.lock.state.value != LockState.NoVault)))

    val shown: StateFlow<ShownScreen> = current.asStateFlow()

    init {
        scope.launch { services.lock.state.collect(::follow) }
    }

    /** The user wants to go to [screen]. */
    fun open(screen: Screen) = current.value.unlessBusy { dispatch(NavigationEvent.Open(screen)) }

    /** Whether [back] stays in the app. Otherwise the system leaves it. */
    val canGoBack: Boolean get() = current.value.run { model?.hasStepBack == true || screen.canGoBack }

    fun back() = current.value.unlessBusy {
        val model = current.value.model
        if (model?.hasStepBack == true) model.stepBack() else dispatch(NavigationEvent.Back)
    }

    /** The access to Nextcloud that could not be revoked, for a phone without a vault. */
    val leftAccess: StateFlow<LeftAccess?> get() = services.connection.leftAccess

    /** Continues the login of [Logins.savedValues], after Android has ended the app. */
    fun restoreLogin(values: Map<String, String>) {
        val hasVault = services.lock.state.value != LockState.NoVault
        if (current.value.screen == Screen.start(hasVault) && services.logins.restore(values)) {
            current.value = models.show(Screen.start(hasVault, loginWaits = true))
        }
    }

    /** The user has chosen the KeePass [file] that becomes the vault of this phone. */
    fun vaultFileChosen(file: PickedFile) = current.value.unlessBusy {
        models.vaultFile = file
        val replacesFile = current.value.screen == Screen.OpenVault
        if (replacesFile) current.value = models.show(Screen.OpenVault) else open(Screen.OpenVault)
    }

    /** The user has chosen an [image] with a QR code. If the app was locked meanwhile, it is read after unlocking. */
    fun imageChosen(image: PickedImage) = current.value.unlessBusy {
        val reader = current.value.model as? ImageReader
        if (reader == null) {
            models.image = image
            dispatch(NavigationEvent.Open(Screen.Scan))
        } else {
            reader.read(image)
        }
    }

    /** The user has chosen the [target] of a copy. The app may be locked by now, so this needs no open vault. */
    fun copyTargetChosen(target: PickedTarget) {
        scope.launch {
            val file = services.vaultFile()
            val outcome = CopyOutcome(target.name, isSaved = file != null && target.write(file))
            val settings = current.value.model as? SettingsModel
            if (settings == null) {
                models.copy = outcome
                dispatch(NavigationEvent.Open(Screen.Settings))
            } else {
                settings.copy = outcome
            }
        }
    }

    fun lock() = services.lock.lock()

    private fun follow(state: LockState): Unit = when (state) {
        LockState.NoVault -> dispatch(NavigationEvent.VaultRemoved)
        is LockState.Locked -> dispatch(NavigationEvent.Locked)
        is LockState.Opening -> Unit
        is LockState.Unlocked -> {
            // Only one of them fits the screen.
            dispatch(NavigationEvent.VaultStored)
            dispatch(NavigationEvent.Unlocked(services.quickUnlock.isChosen))
            if (models.image != null) dispatch(NavigationEvent.Open(Screen.Scan))
            if (models.copy != null) dispatch(NavigationEvent.Open(Screen.Settings)) else Unit
        }
    }

    private fun dispatch(event: NavigationEvent) {
        val before = current.value.screen
        val screen = before.after(event)
        if (screen == before) return
        // The login only outlives its screen while the app is locked.
        val keepsLogin = screen is Screen.Connect || screen is Screen.Unlock && screen.loginWaits
        if (!keepsLogin) services.logins.drop()
        current.value = models.show(screen)
        readWaitingImage()
    }

    /** An image that was chosen before is read as soon as the screen for it is there. */
    private fun readWaitingImage() {
        val image = models.image ?: return
        val scan = current.value.model as? ScanModel ?: return
        models.image = null
        scan.read(image)
    }
}

/** The app is in front of the user again. */
fun AppModel.resumed() = when (val model = shown.value.model) {
    is UnlockModel -> model.askForFingerprint()
    is QuickUnlockSetupModel -> model.checkFingerprint()
    else -> Unit
}

/** The user has left the app, which may still be unlocked on return. */
fun AppModel.left() {
    shown.value.model?.left()
}

private fun ShownScreen.unlessBusy(action: () -> Unit) {
    if (model?.isBusy != true) action()
}
