package de.drehtuer.nextauth.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.ui.theme.NextAuthTheme

/** The root of the user interface. It only shows the app's name until the screens exist. */
@Composable
fun App() {
    NextAuthTheme {
        Surface(Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Text("NextAuth")
            }
        }
    }
}
