package de.drehtuer.nextauth.ui.connect

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.nextcloud.FakeLoginFlowService
import de.drehtuer.nextauth.domain.nextcloud.FakeNextcloud
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp

internal const val ADDRESS = "Address of your Nextcloud"
internal const val SERVER_PASSPHRASE = "the server's passphrase"
internal const val PASSPHRASE_FIELD = "Passphrase of the vault on Nextcloud"

internal val TestPhone.server: FakeNextcloud get() = storage.nextcloud
internal val TestPhone.login: FakeLoginFlowService get() = server.logins

/** Puts a vault with the entry "Server" on the server. */
internal fun TestPhone.putOnServer(passphrase: String) {
    val top = testFolder("NextAuth", parent = null)
    val vault = Vault(listOf(top), listOf(testEntry("Server", top.id)))
    server.remote.put(storage.codec.encode(vault, PassphraseHash.of(passphrase)))
}

/** Shows the screen for connecting for the [test]. */
@OptIn(ExperimentalTestApi::class)
internal fun connect(phone: TestPhone, test: ComposeUiTest.() -> Unit) {
    phone.logins.focusChanged(true)
    if (phone.screen == Screen.EntryList) phone.app.open(Screen.Settings)
    phone.app.open(Screen.Connect(hasVault = phone.files.exists()))
    showApp(phone, test)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.enterAddress(text: String = "cloud.example.org") {
    onNodeWithText(ADDRESS).performTextReplacement(text)
    onNodeWithText(ADDRESS).performImeAction()
    waitForIdle()
}

/** Goes to the browser, allows the access and comes back. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.logIn(phone: TestPhone) {
    enterAddress()
    phone.logins.focusChanged(false)
    phone.login.pollResult = PollResult.Granted(TEST_ACCOUNT)
    phone.logins.focusChanged(true)
    waitForIdle()
}
