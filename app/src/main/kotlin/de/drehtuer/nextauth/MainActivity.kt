package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import de.drehtuer.nextauth.ui.App

class MainActivity : ComponentActivity() {
    private val objects get() = (application as NextAuthApplication).objects

    private val platform = PhonePlatform(this) { objects }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideContentFromOthers()
        enableEdgeToEdge()
        val app = objects.app
        setContent {
            // Read, so that this is done again for the next screen.
            app.shown.collectAsState().value
            BackHandler(enabled = app.canGoBack, onBack = app::back)
            App(app, platform)
        }
    }

    override fun onStart() {
        super.onStart()
        objects.autoLock.appReturned()
    }

    override fun onResume() {
        super.onResume()
        platform.checkCamera()
        objects.app.resumed()
    }

    override fun onStop() {
        super.onStop()
        // When the phone is turned, the activity stops as well, but the user is still there.
        if (isChangingConfigurations) return
        objects.app.left()
        objects.autoLock.appLeft()
    }

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }
}
