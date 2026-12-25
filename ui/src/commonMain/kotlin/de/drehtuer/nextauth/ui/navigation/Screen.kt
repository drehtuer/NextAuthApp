package de.drehtuer.nextauth.ui.navigation

/** The screens of the app. See "Screens" in docs/architecture.adoc. */
sealed interface Screen {
    data object FirstStart : Screen

    data object CreateVault : Screen

    data object OpenVault : Screen

    /** @property hasVault whether the phone has a vault, so that the app returns to the settings afterwards */
    data class Connect(val hasVault: Boolean) : Screen

    /** @property loginWaits whether a login is in progress, which continues after unlocking */
    data class Unlock(val loginWaits: Boolean = false) : Screen

    /** @property isFirst whether no method was chosen yet, as after the vault was stored on this phone */
    data class QuickUnlockSetup(val isFirst: Boolean) : Screen

    data object EntryList : Screen

    data object Scan : Screen

    data object ManualEntry : Screen

    data object GoogleImport : Screen

    /** @property entry the ID of the entry */
    data class EntryDetails(val entry: String) : Screen

    /** @property isFromSettings whether the user came from the settings, and returns there */
    data class RecycleBin(val isFromSettings: Boolean = false) : Screen

    data object Settings : Screen

    data object ChangePassphrase : Screen

    data object Licences : Screen

    companion object {
        /** The screen that the app starts with. */
        fun start(hasVault: Boolean, loginWaits: Boolean = false): Screen = when {
            hasVault -> Unlock(loginWaits)
            loginWaits -> Connect(hasVault = false)
            else -> FirstStart
        }
    }
}

sealed interface NavigationEvent {
    /** The user wants to go to [screen]. */
    data class Open(val screen: Screen) : NavigationEvent

    data object Back : NavigationEvent

    /** What the screen is for was done, for example an entry was added. */
    data object Finished : NavigationEvent

    /** The first vault of this phone is stored and open. */
    data object VaultStored : NavigationEvent

    /** @property isMethodChosen whether the user has ever chosen a quick unlock method, or none, on this phone */
    data class Unlocked(val isMethodChosen: Boolean) : NavigationEvent

    data object Locked : NavigationEvent

    data object VaultRemoved : NavigationEvent
}

/** Whether going back stays in the app. Otherwise the system leaves it. */
val Screen.canGoBack: Boolean get() = after(NavigationEvent.Back) != this

/** The screen after [event]. Events that do not fit the screen are ignored. */
fun Screen.after(event: NavigationEvent): Screen = when (event) {
    is NavigationEvent.Open -> event.screen.takeIf { it in targets() || it is Screen.EntryDetails && hasEntries() }
    NavigationEvent.Back -> previous()
    NavigationEvent.Finished -> if (this == Screen.QuickUnlockSetup(isFirst = true)) Screen.EntryList else previous()
    NavigationEvent.VaultStored -> Screen.QuickUnlockSetup(isFirst = true).takeIf { storesVault() }
    is NavigationEvent.Unlocked -> (this as? Screen.Unlock)?.next(event.isMethodChosen)
    NavigationEvent.Locked -> if (needsUnlockedVault()) Screen.Unlock(loginWaits = this is Screen.Connect) else null
    NavigationEvent.VaultRemoved -> Screen.FirstStart.takeIf { this is Screen.Unlock }
} ?: this

private fun Screen.targets(): Set<Screen> = when (this) {
    Screen.FirstStart -> setOf(Screen.CreateVault, Screen.OpenVault, Screen.Connect(hasVault = false))
    Screen.EntryList ->
        setOf(
            Screen.Scan,
            Screen.ManualEntry,
            Screen.GoogleImport,
            Screen.RecycleBin(),
            Screen.Settings,
            Screen.Connect(hasVault = true),
        )
    Screen.Scan -> setOf(Screen.ManualEntry, Screen.GoogleImport)
    Screen.Settings -> setOf(
        Screen.ChangePassphrase,
        Screen.RecycleBin(isFromSettings = true),
        Screen.Licences,
        Screen.QuickUnlockSetup(isFirst = false),
        Screen.Connect(hasVault = true),
    )
    else -> emptySet()
}

private fun Screen.hasEntries() = this == Screen.EntryList

/** Where the user came from, or null if leaving this screen leaves the app. */
private fun Screen.previous(): Screen? = when (this) {
    Screen.FirstStart, is Screen.Unlock, Screen.EntryList -> null
    Screen.CreateVault, Screen.OpenVault -> Screen.FirstStart
    is Screen.Connect -> if (hasVault) Screen.Settings else Screen.FirstStart
    is Screen.QuickUnlockSetup -> Screen.Settings.takeUnless { isFirst }
    Screen.Scan, Screen.ManualEntry, Screen.GoogleImport, is Screen.EntryDetails, Screen.Settings -> Screen.EntryList
    is Screen.RecycleBin -> if (isFromSettings) Screen.Settings else Screen.EntryList
    Screen.ChangePassphrase, Screen.Licences -> Screen.Settings
}

private fun Screen.storesVault() =
    this == Screen.CreateVault || this == Screen.OpenVault || this == Screen.Connect(hasVault = false)

private fun Screen.Unlock.next(isMethodChosen: Boolean) = when {
    loginWaits -> Screen.Connect(hasVault = true)
    isMethodChosen -> Screen.EntryList
    else -> Screen.QuickUnlockSetup(isFirst = true)
}

/** Whether the screen exists only while the app is unlocked. */
private fun Screen.needsUnlockedVault() = when (this) {
    Screen.FirstStart, Screen.CreateVault, Screen.OpenVault, is Screen.Unlock -> false
    is Screen.Connect -> hasVault
    else -> true
}
