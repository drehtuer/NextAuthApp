package de.drehtuer.nextauth

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.domain.nextcloud.FakeNextcloud
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.storage.FakeSecretCipher
import de.drehtuer.nextauth.storage.PrivateCredentialStore
import de.drehtuer.nextauth.storage.PrivateSyncStore
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.vault.KdbxVaultCodec
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppObjectsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `starts locked if the phone has a vault`() {
        context.filesDir.resolve("auth.kdbx").writeText("a vault")
        assertEquals(Screen.Unlock(), AppObjects(context).app.shown.value.screen)
    }

    @Test
    fun `starts with the first start if it has none`() {
        assertEquals(Screen.FirstStart, AppObjects(context).app.shown.value.screen)
    }

    @Test
    fun `a new phone opens the vault from Nextcloud and stays connected`() {
        val passphrase = PassphraseHash.of("correct horse battery")
        val nextcloud = FakeNextcloud()
        nextcloud.remote.put(KdbxVaultCodec().encode(testVault(), passphrase))
        val cipher = FakeSecretCipher()
        val objects = AppObjects(context, credentialCipher = cipher, nextcloud = nextcloud)
        val login = objects.logins.begin(LoginState.ChoosingPath(TEST_ACCOUNT)).controller
        login.dispatch(LoginEvent.PathConfirmed)
        waitUntil { login.state.value is LoginState.ExistingVault }
        login.dispatch(LoginEvent.PassphraseEntered(passphrase))
        waitUntil { login.state.value is LoginState.Done }
        assertEquals(TEST_ACCOUNT, PrivateCredentialStore(context.filesDir, cipher).load())
        assertEquals(RemotePath.DEFAULT, PrivateSyncStore(context.filesDir).load()?.path)
        assertEquals(TEST_ACCOUNT to RemotePath.DEFAULT, nextcloud.vaults.first())
        // After a restart, the app knows the connection.
        val restarted = AppObjects(context, credentialCipher = cipher, nextcloud = nextcloud)
        assertEquals(Screen.Unlock(), restarted.app.shown.value.screen)
        assertEquals(TEST_ACCOUNT.loginName, restarted.logins.begin().previous?.loginName)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + TIMEOUT
        while (!condition()) {
            check(System.nanoTime() < end) { "This took too long" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(PAUSE)
        }
    }

    private companion object {
        const val TIMEOUT = 30_000_000_000L
        const val PAUSE = 10L
    }
}
