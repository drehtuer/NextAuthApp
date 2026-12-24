package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.folderChoices
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.details.EntryDetailsModel
import de.drehtuer.nextauth.ui.entries.EntryAdding
import de.drehtuer.nextauth.ui.entries.EntryListModel
import de.drehtuer.nextauth.ui.entries.ManualEntryModel
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.lock.UnlockModel
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.scan.PickedImage
import de.drehtuer.nextauth.ui.scan.ScanModel
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import java.util.UUID
import kotlinx.coroutines.CoroutineScope

/**
 * Creates the models of the screens.
 *
 * @param onFinished is called when the user has done what the screen is for
 */
internal class ScreenModels(
    private val services: AppServices,
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit,
) {
    /** The file that the user has chosen to become the vault. */
    var vaultFile: PickedFile? = null

    /** The image that the user has chosen, until it is read. */
    var image: PickedImage? = null

    private var addedEntry: UUID? = null

    fun show(screen: Screen): ShownScreen = when (screen) {
        Screen.CreateVault -> ShownScreen(screen, CreateVaultModel(services.lock, scope))
        Screen.OpenVault -> ShownScreen(screen, vaultFile?.let { OpenVaultModel(it, services.lock, scope) })
        is Screen.Unlock -> ShownScreen(screen, UnlockModel(services.lock, services.serverCopy, scope))
        is Screen.QuickUnlockSetup -> ShownScreen(screen, quickUnlockSetup(screen.isFirst))
        Screen.EntryList -> ShownScreen(
            screen,
            services.lock.session.value?.let { EntryListModel(it.vault, services.now, addedEntry) },
        )
        Screen.Scan -> ShownScreen(screen, services.lock.session.value?.let(::scan))
        Screen.ManualEntry -> ShownScreen(screen, services.lock.session.value?.let(::manualEntry))
        is Screen.EntryDetails -> ShownScreen(screen, services.lock.session.value?.let { details(it, screen.entry) })
        else -> ShownScreen(screen)
    }

    /** An image that was chosen before is read at once. */
    private fun scan(session: VaultSession) = ScanModel(adding(session), scope).also { model ->
        image?.let(model::read)
        image = null
    }

    private fun manualEntry(session: VaultSession) =
        ManualEntryModel(adding(session), session.vault.value?.folderChoices().orEmpty(), onDiscarded = onFinished)

    private fun details(session: VaultSession, entry: String) = services.run {
        EntryDetailsModel(session, UUID.fromString(entry), unlockAgain, qrCodes, now, scope)
    }

    private fun adding(session: VaultSession) = EntryAdding(session, services.now, scope, onAdded = ::finishedWith)

    /** Back in the list, the code of the new entry is visible, because the website usually asks for it now. */
    private fun finishedWith(entry: UUID) {
        addedEntry = entry
        onFinished()
        addedEntry = null
    }

    private fun quickUnlockSetup(isFirst: Boolean): QuickUnlockSetupModel {
        val active = (services.lock.state.value as? LockState.Unlocked)?.quickUnlock?.method
        return QuickUnlockSetupModel(services.quickUnlock, active.takeUnless { isFirst }, scope, onFinished)
    }
}
