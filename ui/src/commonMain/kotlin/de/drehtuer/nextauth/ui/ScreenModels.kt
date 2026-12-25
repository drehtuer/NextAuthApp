package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.connect.ConnectModel
import de.drehtuer.nextauth.ui.details.EntryDetailsModel
import de.drehtuer.nextauth.ui.entries.EntryAdding
import de.drehtuer.nextauth.ui.entries.EntryListModel
import de.drehtuer.nextauth.ui.entries.ListPosition
import de.drehtuer.nextauth.ui.entries.ManualEntryModel
import de.drehtuer.nextauth.ui.google.ImportModel
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.lock.UnlockModel
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.recyclebin.RecycleBinModel
import de.drehtuer.nextauth.ui.scan.PickedImage
import de.drehtuer.nextauth.ui.scan.ScanModel
import de.drehtuer.nextauth.ui.settings.ChangePassphraseModel
import de.drehtuer.nextauth.ui.settings.CopyOutcome
import de.drehtuer.nextauth.ui.settings.SettingsModel
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import java.util.UUID
import kotlinx.coroutines.CoroutineScope

/**
 * Creates the models of the screens.
 *
 * @param onFinished is called when the user has done what the screen is for
 * @param onExport is called when an export of Google Authenticator was found, which is then imported
 */
internal class ScreenModels(
    private val services: AppServices,
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit,
    private val onExport: () -> Unit,
) {
    /** The file that the user has chosen to become the vault. */
    var vaultFile: PickedFile? = null

    /** The image that the user has chosen, until it is read. */
    var image: PickedImage? = null

    /** The outcome of an export, until the settings show it. */
    var copy: CopyOutcome? = null

    /** The codes of an export that were read by scanning, until the import begins. */
    private var exportCodes = emptyList<String>()

    private var addedEntry: UUID? = null
    private var position = ListPosition()

    fun show(screen: Screen): ShownScreen {
        val model = when (screen) {
            Screen.CreateVault -> CreateVaultModel(services.lock, scope)
            Screen.OpenVault -> vaultFile?.let { OpenVaultModel(it, services.lock, scope) }
            is Screen.Unlock -> {
                position = ListPosition()
                UnlockModel(services.lock, services.serverCopy, scope)
            }
            is Screen.QuickUnlockSetup -> quickUnlockSetup(screen.isFirst)
            is Screen.Connect -> ConnectModel(services.logins, services.connection.status, screen.hasVault)
            else -> services.lock.session.value?.let { inVault(screen, it) }
        }
        return ShownScreen(screen, model)
    }

    /** The model of a [screen] that works with the open vault. Null if it does not exist yet. */
    private fun inVault(screen: Screen, session: VaultSession): ScreenModel? = when (screen) {
        Screen.EntryList -> EntryListModel(session, services, scope, position, addedEntry)
        Screen.Scan -> ScanModel(adding(session), scope) {
            exportCodes = it
            onExport()
        }
        Screen.GoogleImport -> import(session)
        Screen.ManualEntry ->
            ManualEntryModel(adding(session), session.vault.value?.folderChoices().orEmpty(), onDiscarded = onFinished)
        is Screen.EntryDetails ->
            EntryDetailsModel(session, UUID.fromString(screen.entry), services, scope, onDeleted = onFinished)
        is Screen.RecycleBin -> RecycleBinModel(session, services.now, scope)
        Screen.Settings -> settings(session)
        Screen.ChangePassphrase -> ChangePassphraseModel(session, scope)
        else -> null
    }

    /** Afterwards, the list shows the folder with the new entries. */
    private fun import(session: VaultSession): ImportModel {
        val codes = exportCodes
        exportCodes = emptyList()
        return ImportModel(
            session,
            services.now,
            scope,
            codes,
            position.folder,
            onImported = { position = ListPosition(it) },
            onFinished,
        )
    }

    private fun adding(session: VaultSession) = EntryAdding(session, services.now, scope, position.folder) {
        finishedWith(it, session.vault.value)
    }

    /** Back in the list, the code of the new entry is visible, because the website usually asks for it now. */
    private fun finishedWith(entry: UUID, vault: Vault?) {
        addedEntry = entry
        position = ListPosition(vault?.entries?.find { it.id == entry }?.folder?.takeIf { it != vault.topLevel.id })
        onFinished()
        addedEntry = null
    }

    private fun settings(session: VaultSession) =
        SettingsModel(services, session.vault, activeMethod ?: QuickUnlockMethod.NONE, copy, scope).also { copy = null }

    private val activeMethod: QuickUnlockMethod?
        get() = (services.lock.state.value as? LockState.Unlocked)?.quickUnlock?.method

    private fun quickUnlockSetup(isFirst: Boolean) = QuickUnlockSetupModel(
        services.quickUnlock,
        services.unlockAgain,
        activeMethod.takeUnless { isFirst },
        scope,
        onFinished,
    )
}
