package de.drehtuer.nextauth

import android.app.Application
import de.drehtuer.nextauth.storage.PrivateVaultFiles
import de.drehtuer.nextauth.ui.navigation.Navigator
import de.drehtuer.nextauth.ui.navigation.Screen

/** Holds what belongs to the process and not to a screen. */
class NextAuthApplication : Application() {
    val navigator by lazy { Navigator(Screen.start(hasVault = PrivateVaultFiles(filesDir).exists())) }
}
