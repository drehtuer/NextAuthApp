package de.drehtuer.nextauth.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.ui.connect.ConnectModel
import de.drehtuer.nextauth.ui.connect.ConnectScreen
import de.drehtuer.nextauth.ui.details.EntryDetailsModel
import de.drehtuer.nextauth.ui.details.EntryDetailsScreen
import de.drehtuer.nextauth.ui.entries.AddActions
import de.drehtuer.nextauth.ui.entries.EntryListActions
import de.drehtuer.nextauth.ui.entries.EntryListModel
import de.drehtuer.nextauth.ui.entries.EntryListScreen
import de.drehtuer.nextauth.ui.entries.ManualEntryModel
import de.drehtuer.nextauth.ui.entries.ManualEntryScreen
import de.drehtuer.nextauth.ui.google.ImportModel
import de.drehtuer.nextauth.ui.google.ImportScreen
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupScreen
import de.drehtuer.nextauth.ui.lock.UnlockModel
import de.drehtuer.nextauth.ui.lock.UnlockScreen
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.navigation.canGoBack
import de.drehtuer.nextauth.ui.recyclebin.RecycleBinModel
import de.drehtuer.nextauth.ui.recyclebin.RecycleBinScreen
import de.drehtuer.nextauth.ui.scan.ScanModel
import de.drehtuer.nextauth.ui.scan.ScanScreen
import de.drehtuer.nextauth.ui.settings.ChangePassphraseModel
import de.drehtuer.nextauth.ui.settings.ChangePassphraseScreen
import de.drehtuer.nextauth.ui.settings.LicencesScreen
import de.drehtuer.nextauth.ui.settings.SettingsModel
import de.drehtuer.nextauth.ui.settings.SettingsScreen
import de.drehtuer.nextauth.ui.theme.NextAuthTheme
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.CreateVaultScreen
import de.drehtuer.nextauth.ui.vault.FirstStartScreen
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultScreen

/** The root of the user interface. It shows the current screen of [app]. */
@Composable
fun App(app: AppModel, platform: Platform) {
    val shown by app.shown.collectAsState()
    NextAuthTheme {
        Surface(Modifier.fillMaxSize()) {
            when (val model = shown.model) {
                is EntryListModel -> EntryListScreen(
                    model,
                    EntryListActions(
                        AddActions(
                            onScan = { app.open(Screen.Scan) },
                            onImage = platform::pickImage,
                            onType = { app.open(Screen.ManualEntry) },
                            onImport = { app.open(Screen.GoogleImport) },
                        ),
                        onDetails = { app.open(Screen.EntryDetails(it.id.toString())) },
                        app::open,
                        platform::saveCopy,
                        app::lock,
                        platform::copySecret,
                    ),
                )
                is EntryDetailsModel ->
                    EntryDetailsScreen(model, app::back, platform::openLink, platform::copySecret)
                is SettingsModel ->
                    SettingsScreen(model, platform.version, app::back, app::open, platform::saveCopy)
                is ChangePassphraseModel -> ChangePassphraseScreen(model, app::back)
                is RecycleBinModel -> RecycleBinScreen(model, app::back)
                is ScanModel -> ScanScreen(model, platform, app::back) { app.open(Screen.ManualEntry) }
                is ImportModel -> ImportScreen(model, platform, app::back)
                is ManualEntryModel -> ManualEntryScreen(model, app::back)
                else -> ScreenBeforeVault(shown, app, platform)
            }
        }
    }
}

/** The screens that lead to an open vault, and those without a model. */
@Composable
private fun ScreenBeforeVault(shown: ShownScreen, app: AppModel, platform: Platform) = when (val model = shown.model) {
    is CreateVaultModel -> CreateVaultScreen(model, app::back)
    is OpenVaultModel -> OpenVaultScreen(model, app::back, platform::pickVaultFile)
    is ConnectModel -> ConnectScreen(model, app::back, platform::openLink)
    is UnlockModel -> UnlockScreen(model)
    is QuickUnlockSetupModel -> QuickUnlockSetupScreen(model, if (shown.screen.canGoBack) app::back else null)
    else -> ScreenWithoutModel(shown.screen, app, platform)
}

@Composable
private fun ScreenWithoutModel(screen: Screen, app: AppModel, platform: Platform) = when (screen) {
    Screen.FirstStart -> FirstStartScreen(
        app.leftAccess.collectAsState().value,
        onCreate = { app.open(Screen.CreateVault) },
        onNextcloud = { app.open(Screen.Connect(hasVault = false)) },
        onFile = platform::pickVaultFile,
    )
    Screen.Licences -> LicencesScreen(app::back)
    // The others have a model, unless the app is just being locked.
    else -> Unit
}
