package de.drehtuer.nextauth.ui.navigation

import de.drehtuer.nextauth.ui.navigation.NavigationEvent.Back
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.Finished
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.Locked
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.Open
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.Unlocked
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.VaultRemoved
import de.drehtuer.nextauth.ui.navigation.NavigationEvent.VaultStored
import de.drehtuer.nextauth.ui.navigation.Screen.ChangePassphrase
import de.drehtuer.nextauth.ui.navigation.Screen.Connect
import de.drehtuer.nextauth.ui.navigation.Screen.CreateVault
import de.drehtuer.nextauth.ui.navigation.Screen.EntryDetails
import de.drehtuer.nextauth.ui.navigation.Screen.EntryList
import de.drehtuer.nextauth.ui.navigation.Screen.FirstStart
import de.drehtuer.nextauth.ui.navigation.Screen.GoogleImport
import de.drehtuer.nextauth.ui.navigation.Screen.Licences
import de.drehtuer.nextauth.ui.navigation.Screen.ManualEntry
import de.drehtuer.nextauth.ui.navigation.Screen.OpenVault
import de.drehtuer.nextauth.ui.navigation.Screen.QuickUnlockSetup
import de.drehtuer.nextauth.ui.navigation.Screen.RecycleBin
import de.drehtuer.nextauth.ui.navigation.Screen.Scan
import de.drehtuer.nextauth.ui.navigation.Screen.Settings
import de.drehtuer.nextauth.ui.navigation.Screen.Unlock
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

/** Every pair of screen and event. A pair that is not in [handled] has to be ignored. */
class ScreenTest {
    private val firstConnect = Connect(hasVault = false)
    private val laterConnect = Connect(hasVault = true)
    private val firstSetup = QuickUnlockSetup(isFirst = true)
    private val laterSetup = QuickUnlockSetup(isFirst = false)
    private val details = EntryDetails("id")

    private val main = listOf(
        firstSetup,
        laterSetup,
        EntryList,
        Scan,
        ManualEntry,
        GoogleImport,
        details,
        RecycleBin,
        Settings,
        ChangePassphrase,
        Licences,
    )
    private val screens = main + listOf(
        FirstStart,
        CreateVault,
        OpenVault,
        firstConnect,
        laterConnect,
        Unlock(),
        Unlock(loginWaits = true),
    )

    private val events =
        screens.map(::Open) + listOf(Back, Finished, VaultStored, Unlocked(true), Unlocked(false), Locked, VaultRemoved)

    /** The screens that both going back and finishing lead to. */
    private val previous = mapOf(
        CreateVault to FirstStart,
        OpenVault to FirstStart,
        firstConnect to FirstStart,
        laterConnect to Settings,
        laterSetup to Settings,
        Scan to EntryList,
        ManualEntry to EntryList,
        GoogleImport to EntryList,
        details to EntryList,
        RecycleBin to EntryList,
        Settings to EntryList,
        ChangePassphrase to Settings,
        Licences to Settings,
    )

    private val opened = mapOf(
        FirstStart to listOf(CreateVault, OpenVault, firstConnect),
        EntryList to listOf(Scan, ManualEntry, GoogleImport, details, RecycleBin, Settings),
        Scan to listOf(ManualEntry, GoogleImport),
        Settings to listOf(laterSetup, laterConnect, ChangePassphrase, Licences),
    )

    private val handled: Map<Pair<Screen, NavigationEvent>, Screen> = buildMap {
        for ((screen, target) in previous) {
            put(screen to Back, target)
            put(screen to Finished, target)
        }
        for ((screen, targets) in opened) {
            for (target in targets) put(screen to Open(target), target)
        }
        put(firstSetup to Finished, EntryList)
        for (screen in listOf(CreateVault, OpenVault, firstConnect)) put(screen to VaultStored, firstSetup)
        for (screen in main) put(screen to Locked, Unlock())
        put(laterConnect to Locked, Unlock(loginWaits = true))
        put(Unlock() to Unlocked(true), EntryList)
        put(Unlock() to Unlocked(false), firstSetup)
        put(Unlock(loginWaits = true) to Unlocked(true), laterConnect)
        put(Unlock(loginWaits = true) to Unlocked(false), laterConnect)
        put(Unlock() to VaultRemoved, FirstStart)
        put(Unlock(loginWaits = true) to VaultRemoved, FirstStart)
    }

    @Test
    fun `every event on every screen`() {
        for (screen in screens) {
            for (event in events) {
                assertEquals(handled[screen to event] ?: screen, screen.after(event), "$event on $screen")
            }
        }
        assertTrue(handled.keys.all { (screen, event) -> screen in screens && event in events })
    }

    @Test
    fun `going back leaves the app only from the screens without a previous one`() {
        assertEquals(previous.keys, screens.filter { it.canGoBack }.toSet())
    }

    @Test
    fun `the app starts locked, or without a vault at the first start`() {
        assertEquals(FirstStart, Screen.start(hasVault = false))
        assertEquals(Unlock(), Screen.start(hasVault = true))
        assertEquals(Unlock(loginWaits = true), Screen.start(hasVault = true, loginWaits = true))
        assertEquals(firstConnect, Screen.start(hasVault = false, loginWaits = true))
    }

    @Test
    fun `the navigator follows the events`() {
        val navigator = Navigator(FirstStart)
        navigator.dispatch(Open(CreateVault))
        navigator.dispatch(Unlocked(true))
        assertEquals(CreateVault, navigator.screen.value)
        navigator.dispatch(VaultStored)
        assertEquals(firstSetup, navigator.screen.value)
        assertFalse(navigator.screen.value.canGoBack)
    }
}
