package de.drehtuer.nextauth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.drehtuer.nextauth.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideContentFromOthers()
        enableEdgeToEdge()
        setContent { App() }
    }

    /** Keeps the app out of screenshots, screen recordings, shared screens and the preview in the app switcher. */
    private fun hideContentFromOthers() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setRecentsScreenshotEnabled(false)
    }
}
