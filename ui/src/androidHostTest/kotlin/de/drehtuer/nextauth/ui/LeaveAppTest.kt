package de.drehtuer.nextauth.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.connect.ConnectModel
import de.drehtuer.nextauth.ui.entries.EntryListModel
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.settings.ChangePassphraseModel
import de.drehtuer.nextauth.ui.settings.SettingsModel
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import kotlin.test.assertEquals
import org.junit.Test

/** Whoever opens the app next must not find a passphrase that was typed before. */
class LeaveAppTest {
    private val typed = "correct horse batery"

    @Test
    fun `a passphrase that was typed for a file is forgotten`() {
        val phone = TestPhone()
        phone.app.vaultFileChosen(phone.vaultFile(testVault()))
        val file = phone.model<OpenVaultModel>().passphrase
        file.setTextAndPlaceCursorAtEnd(typed)
        phone.app.left()
        assertEquals("", file.text.toString())
        phone.app.back()
        phone.app.open(Screen.Connect(hasVault = false))
        val server = phone.model<ConnectModel>().passphrase
        server.setTextAndPlaceCursorAtEnd(typed)
        phone.app.left()
        assertEquals("", server.text.toString())
    }

    @Test
    fun `so is one that was changed on another device, and the current one`() {
        val phone = TestPhone(testVault()).unlocked()
        val inList = phone.model<EntryListModel>().sync.passphrase
        inList.setTextAndPlaceCursorAtEnd(typed)
        phone.app.left()
        assertEquals("", inList.text.toString())
        phone.app.open(Screen.Settings)
        val inSettings = phone.model<SettingsModel>().sync.passphrase
        inSettings.setTextAndPlaceCursorAtEnd(typed)
        phone.app.left()
        assertEquals("", inSettings.text.toString())
        phone.app.open(Screen.ChangePassphrase)
        val change = phone.model<ChangePassphraseModel>()
        change.current.setTextAndPlaceCursorAtEnd(typed)
        change.new.passphrase.setTextAndPlaceCursorAtEnd("a new passphrase")
        phone.app.left()
        assertEquals("", change.current.text.toString())
        assertEquals("a new passphrase", change.new.passphrase.text.toString())
    }

    @Test
    fun `a new passphrase stays, because the user may be storing it in another app`() {
        val phone = TestPhone()
        phone.app.open(Screen.CreateVault)
        val new = phone.model<CreateVaultModel>().new.passphrase
        new.setTextAndPlaceCursorAtEnd(typed)
        phone.app.left()
        assertEquals(typed, new.text.toString())
    }
}
