package de.drehtuer.nextauth.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.domain.lock.AgainResult
import de.drehtuer.nextauth.domain.lock.FakePhone
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.GreyPicture
import de.drehtuer.nextauth.domain.qr.QrCodes
import de.drehtuer.nextauth.domain.qr.QrPattern
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.scan.CameraAccess
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

const val PASSPHRASE = "correct horse battery"

/** The app as on a phone, but with everything in memory and without waiting. */
class TestPhone(vault: Vault? = null) : Platform {
    val storage = FakePhone().apply { if (vault != null) store(vault, PASSPHRASE) }
    val files get() = storage.files

    private var current: Pair<FakePhone.Process, AppModel>? = null
    private val running
        get() = current ?: storage.Process().let { process ->
            val services =
                AppServices(
                    process.lock,
                    process.quickUnlock,
                    process.serverCopy,
                    process.unlockAgain,
                    qrCodes,
                    process.settings,
                    process.sync,
                    process.connection,
                    process.logins,
                    process.store::file,
                ) {
                    time
                }
            process to AppModel(services, CoroutineScope(Dispatchers.Unconfined))
        }.also { current = it }

    val lock get() = running.first.lock
    val app get() = running.second
    val logins get() = running.first.logins
    val sync get() = running.first.sync
    val quickUnlock get() = running.first.quickUnlock

    /** How often the user was asked to choose a file. */
    var picks = 0

    /** What the user has copied. */
    var copied: String? = null

    /** The phone's clock. */
    var time = TEST_TIME

    val screen get() = app.shown.value.screen

    inline fun <reified T : ScreenModel> model(): T = app.shown.value.model as T

    /** Ends the app, so that it starts again with what is stored. */
    fun restart() {
        current = null
    }

    /** Opens the vault, chooses the method of [input] for quick unlock, or none, and starts the app again. */
    fun lockWith(input: QuickUnlockInput?) = runBlocking {
        lock.unlock(PASSPHRASE)
        val again = running.first.unlockAgain.check(PASSPHRASE) as AgainResult.Accepted
        assertNull(quickUnlock.choose(input, again.proof))
        restart()
    }

    override fun pickVaultFile() {
        picks++
    }

    override val cameraAccess = MutableStateFlow(CameraAccess.OPEN)

    /** What the user answers when asked for the camera. */
    var cameraAnswer = CameraAccess.ALLOWED

    /** The texts that QR codes were created of. */
    val qrTexts = mutableListOf<String>()
    private val qrCodes = object : QrCodes {
        override fun read(picture: GreyPicture) = error("not used")

        override fun create(text: String) = QrPattern(1, booleanArrayOf(true)).also { qrTexts += text }
    }

    /** What the app has asked the system for. */
    val requests = mutableListOf<String>()

    /** Shows QR codes to the camera. */
    var showToCamera: (List<FoundCode>) -> Unit = {}

    override fun requestCamera() {
        requests += "camera"
        cameraAccess.value = cameraAnswer
    }

    override fun openAppSettings() {
        requests += "settings"
    }

    @Composable
    override fun Camera(onCodes: (List<FoundCode>) -> Unit, modifier: Modifier) {
        showToCamera = onCodes
        Text("Camera picture", modifier)
    }

    override fun openLink(link: String) {
        requests += link
    }

    override val version = "1.2.3"

    override fun saveCopy(name: String) {
        requests += "copy $name"
    }

    override fun pickImage() {
        requests += "image"
    }

    override fun pickImages() {
        requests += "images"
    }

    override fun copySecret(text: String) {
        copied = text
    }

    /** Opens the vault, for tests of the screens behind. */
    fun unlocked() = apply {
        lockWith(null)
        runBlocking { lock.unlock(PASSPHRASE) }
    }

    fun vaultFile(vault: Vault, passphrase: String = PASSPHRASE): PickedFile {
        val content = storage.codec.encode(vault, PassphraseHash.of(passphrase))
        return PickedFile("backup.kdbx") { content }
    }

    fun storedVault(passphrase: String = PASSPHRASE): Vault = storage.storedVault(passphrase)
}

/** Shows the app of [phone] for the [test], and checks the screen that it ends on for users of a screen reader. */
@OptIn(ExperimentalTestApi::class)
fun showApp(phone: TestPhone, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
    setContent { App(phone.app, phone) }
    test()
    assertUsableWithScreenReader()
}

/** Enters [pin] with the keys of the app and confirms it. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.enterPin(pin: String) {
    for (digit in pin) click("$digit")
    onNodeWithContentDescription("Unlock").performScrollTo().performClick()
}

/** Clicks on [text] in the content of the screen. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.click(text: String): SemanticsNodeInteraction {
    assertUsableWithScreenReader()
    return onNodeWithText(text).performScrollTo().performClick()
}
