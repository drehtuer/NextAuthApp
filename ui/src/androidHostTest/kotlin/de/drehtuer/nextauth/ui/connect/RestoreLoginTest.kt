package de.drehtuer.nextauth.ui.connect

import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.TEST_LOGIN
import de.drehtuer.nextauth.domain.nextcloud.toSavedValues
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** A login that Android has kept while the app was ended. */
class RestoreLoginTest {
    @Test
    fun `a login that was waiting goes on after the app was ended`() = runTest {
        for (vault in listOf(testVault(), null)) {
            val phone = TestPhone(vault)
            val login = LoginState.WaitingForBrowser("https://cloud.example.org", TEST_LOGIN, TEST_TIME)
            phone.app.restoreLogin(emptyMap())
            assertNull(phone.logins.current)
            phone.app.restoreLogin(login.toSavedValues())
            if (vault != null) {
                assertEquals(Screen.Unlock(loginWaits = true), phone.screen)
                phone.lock.unlock(PASSPHRASE)
            }
            assertEquals(Screen.Connect(hasVault = vault != null), phone.screen)
            assertEquals(login, phone.model<ConnectModel>().state.value)
        }
    }

    @Test
    fun `a login is not restored in the middle of something else`() {
        val phone = TestPhone()
        phone.app.open(Screen.CreateVault)
        phone.app.restoreLogin(LoginState.EnteringUrl("cloud").toSavedValues())
        assertEquals(Screen.CreateVault, phone.screen)
        assertNull(phone.logins.current)
    }

    @Test
    fun `removing the vault drops a waiting login`() = runTest {
        val phone = TestPhone(testVault())
        phone.app.restoreLogin(LoginState.Expired("https://cloud.example.org").toSavedValues())
        phone.lock.remove()
        assertEquals(Screen.FirstStart, phone.screen)
        assertNull(phone.logins.current)
    }
}
