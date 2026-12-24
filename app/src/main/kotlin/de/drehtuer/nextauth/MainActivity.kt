package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.drehtuer.nextauth.storage.pickedFile
import de.drehtuer.nextauth.ui.App
import de.drehtuer.nextauth.ui.Platform
import de.drehtuer.nextauth.ui.navigation.canGoBack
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
            val shown by app.shown.collectAsState()
            BackHandler(enabled = shown.screen.canGoBack, onBack = app::back)
            App(app, platform = this)
        }
    }

    // KeePass files have no type of their own that all apps know.
    override fun pickVaultFile() = vaultFilePicker.launch(arrayOf("*/*"))

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }
}
