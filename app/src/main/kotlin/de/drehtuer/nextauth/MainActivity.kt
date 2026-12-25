package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import de.drehtuer.nextauth.ui.App
import de.drehtuer.nextauth.ui.common.LocalFieldWindow
import de.drehtuer.nextauth.ui.resumed

class MainActivity : ComponentActivity() {
    private val objects get() = (application as NextAuthApplication).objects

    private val platform = PhonePlatform(this) { objects }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideContentFromOthers()
        enableEdgeToEdge()
        val app = objects.app
        savedInstanceState?.getBundle(LOGIN)?.let { saved ->
            app.restoreLogin(saved.keySet().associateWith { saved.getString(it).orEmpty() })
        }
        setContent {
            // Read, so that this is done again for the next screen.
            app.shown.collectAsState().value
            BackHandler(enabled = app.canGoBack, onBack = app::back)
            CompositionLocalProvider(LocalFieldWindow provides { KeepFromAutofill() }) { App(app, platform) }
        }
    }

    override fun onStart() {
        super.onStart()
        objects.windows.started()
    }

    override fun onResume() {
        super.onResume()
        platform.checkCamera()
        objects.app.resumed()
    }

    /** Tells when the user is back from the browser. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        objects.logins.focusChanged(hasFocus)
    }

    /** Android keeps a waiting login if it ends the app while the browser is open. Nothing else is saved. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val login = Bundle()
        for ((name, value) in objects.logins.savedValues()) login.putString(name, value)
        outState.putBundle(LOGIN, login)
    }

    override fun onStop() {
        super.onStop()
        objects.windows.stopped(isRecreated = isChangingConfigurations)
    }

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }

    private companion object {
        const val LOGIN = "login"
    }
}
