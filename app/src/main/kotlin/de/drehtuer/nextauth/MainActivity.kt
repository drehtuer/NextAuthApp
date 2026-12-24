package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.collectAsState
import de.drehtuer.nextauth.storage.pickedFile
import de.drehtuer.nextauth.ui.App
import de.drehtuer.nextauth.ui.Platform
import kotlinx.coroutines.launch

class MainActivity :
    ComponentActivity(),
    Platform {
    private val objects get() = (application as NextAuthApplication).objects

    // Registered here, so that the answer also arrives if Android has ended the app meanwhile.
    private val vaultFilePicker = registerForActivityResult(OpenDocument()) { uri ->
        val resolver = applicationContext.contentResolver
        if (uri != null) objects.scope.launch { objects.app.vaultFileChosen(resolver.pickedFile(uri)) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideContentFromOthers()
        enableEdgeToEdge()
        val app = objects.app
        setContent {
            // Read, so that this is done again for the next screen.
            app.shown.collectAsState().value
            BackHandler(enabled = app.canGoBack, onBack = app::back)
            App(app, platform = this)
        }
    }

    override fun onStart() {
        super.onStart()
        objects.autoLock.appReturned()
    }

    override fun onResume() {
        super.onResume()
        objects.app.resumed()
    }

    override fun onStop() {
        super.onStop()
        // When the phone is turned, the activity stops as well, but the user is still there.
        if (isChangingConfigurations) return
        objects.app.left()
        objects.autoLock.appLeft()
    }

    // KeePass files have no type of their own that all apps know.
    override fun pickVaultFile() = vaultFilePicker.launch(arrayOf("*/*"))

    override fun copyCode(code: String) = copySensitive(this, code)

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }
}
