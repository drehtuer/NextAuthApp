package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.drehtuer.nextauth.ui.App
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.canGoBack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideContentFromOthers()
        enableEdgeToEdge()
        val navigator = (application as NextAuthApplication).navigator
        setContent {
            val screen by navigator.screen.collectAsState()
            BackHandler(enabled = screen.canGoBack) { navigator.dispatch(NavigationEvent.Back) }
            App(navigator)
        }
    }

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }
}
