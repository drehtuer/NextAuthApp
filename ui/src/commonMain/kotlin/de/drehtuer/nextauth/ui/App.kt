package de.drehtuer.nextauth.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.ui.navigation.Navigator
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.theme.NextAuthTheme

/** The root of the user interface. It shows the current screen of the [navigator]. */
@Composable
fun App(navigator: Navigator) {
    val screen by navigator.screen.collectAsState()
    NextAuthTheme {
        Surface(Modifier.fillMaxSize()) {
            Placeholder(screen)
        }
    }
}

/** Stands for a screen that does not exist yet. */
@Composable
private fun Placeholder(screen: Screen) {
    Box(contentAlignment = Alignment.Center) {
        Text("NextAuth: ${screen::class.simpleName}")
    }
}
