package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlockSetup
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.lock.UnlockModel
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.navigation.after
import de.drehtuer.nextauth.ui.navigation.canGoBack
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the screens need of the domain. */
class AppServices(val lock: LockController, val quickUnlock: QuickUnlockSetup, val serverCopy: ServerCopyCheck)

/**
 * Holds the current screen, and follows the lock. It belongs to the process, so that turning the phone keeps the screen
 * with its input. Nothing of it is written to the storage. All functions are for the main thread, on which [scope] runs
 * as well.
 */
class AppModel(private val services: AppServices, private val scope: CoroutineScope) {
    private var vaultFile: PickedFile? = null
    private val current =
        MutableStateFlow(show(Screen.start(hasVault = services.lock.state.value != LockState.NoVault)))

    val shown: StateFlow<ShownScreen> = current.asStateFlow()

    init {
        scope.launch { services.lock.state.collect(::follow) }
    }

    /** The user wants to go to [screen]. */
    fun open(screen: Screen) = unlessBusy { dispatch(NavigationEvent.Open(screen)) }

    /** Whether [back] stays in the app. Otherwise the system leaves it. */
    val canGoBack: Boolean get() = current.value.run { model?.hasStepBack == true || screen.canGoBack }

    fun back() = unlessBusy {
        val model = current.value.model
        if (model?.hasStepBack == true) model.stepBack() else dispatch(NavigationEvent.Back)
    }

    /** The app is in front of the user again. */
    fun resumed() = when (val model = current.value.model) {
        is UnlockModel -> model.askForFingerprint()
        is QuickUnlockSetupModel -> model.checkFingerprint()
        else -> Unit
    }

    /** The user has chosen the KeePass [file] that becomes the vault of this phone. */
    fun vaultFileChosen(file: PickedFile) = unlessBusy {
        vaultFile = file
        // On this screen, the user has chosen another file.
        if (current.value.screen == Screen.OpenVault) current.value = show(Screen.OpenVault) else open(Screen.OpenVault)
    }

    private fun follow(state: LockState) = when (state) {
        LockState.NoVault -> dispatch(NavigationEvent.VaultRemoved)
        is LockState.Locked -> dispatch(NavigationEvent.Locked)
        is LockState.Opening -> Unit
        is LockState.Unlocked -> {
            // Only one of them fits the screen.
            dispatch(NavigationEvent.VaultStored)
            dispatch(NavigationEvent.Unlocked(services.quickUnlock.isChosen))
        }
    }

    private fun dispatch(event: NavigationEvent) {
        val before = current.value.screen
        val screen = before.after(event)
        if (screen != before) current.value = show(screen)
    }

    private fun show(screen: Screen): ShownScreen = when (screen) {
        Screen.CreateVault -> ShownScreen(screen, CreateVaultModel(services.lock, scope))
        Screen.OpenVault -> ShownScreen(screen, vaultFile?.let { OpenVaultModel(it, services.lock, scope) })
        is Screen.Unlock -> ShownScreen(screen, UnlockModel(services.lock, services.serverCopy, scope))
        is Screen.QuickUnlockSetup -> ShownScreen(screen, quickUnlockSetup(screen.isFirst))
        else -> ShownScreen(screen)
    }

    private fun quickUnlockSetup(isFirst: Boolean): QuickUnlockSetupModel {
        val active = (services.lock.state.value as? LockState.Unlocked)?.quickUnlock?.method
        return QuickUnlockSetupModel(services.quickUnlock, active.takeUnless { isFirst }, scope) {
            dispatch(NavigationEvent.Finished)
        }
    }

    private fun unlessBusy(action: () -> Unit) {
        if (current.value.model?.isBusy != true) action()
    }
}
