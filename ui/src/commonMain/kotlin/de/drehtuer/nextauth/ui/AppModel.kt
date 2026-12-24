package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.navigation.after
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the user has entered on one screen, and what became of it. It is gone when the user leaves the screen. */
interface ScreenModel {
    /** Whether something is running that decides on the next screen, so that the user cannot leave before. */
    val isBusy: Boolean
}

/** A [screen] with its [model], which is null if the screen has no state of its own. */
class ShownScreen(val screen: Screen, val model: ScreenModel? = null)

/**
 * Holds the current screen, and follows the lock. It belongs to the process, so that turning the phone keeps the screen
 * with its input. Nothing of it is written to the storage. All functions are for the main thread, on which [scope] runs
 * as well.
 */
class AppModel(private val lock: LockController, private val scope: CoroutineScope) {
    private var vaultFile: PickedFile? = null
    private val current = MutableStateFlow(show(Screen.start(hasVault = lock.state.value != LockState.NoVault)))

    val shown: StateFlow<ShownScreen> = current.asStateFlow()

    init {
        scope.launch { lock.state.collect(::follow) }
    }

    /** The user wants to go to [screen]. */
    fun open(screen: Screen) = unlessBusy { dispatch(NavigationEvent.Open(screen)) }

    fun back() = unlessBusy { dispatch(NavigationEvent.Back) }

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
        is LockState.Unlocked -> dispatch(NavigationEvent.VaultStored)
    }

    private fun dispatch(event: NavigationEvent) {
        val before = current.value.screen
        val screen = before.after(event)
        if (screen != before) current.value = show(screen)
    }

    private fun show(screen: Screen): ShownScreen = when (screen) {
        Screen.CreateVault -> ShownScreen(screen, CreateVaultModel(lock, scope))
        Screen.OpenVault -> ShownScreen(screen, vaultFile?.let { OpenVaultModel(it, lock, scope) })
        else -> ShownScreen(screen)
    }

    private fun unlessBusy(action: () -> Unit) {
        if (current.value.model?.isBusy != true) action()
    }
}
