package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.ui.common.ScreenFrame

@Composable
internal fun FirstStartScreen(onCreate: () -> Unit, onNextcloud: () -> Unit, onFile: () -> Unit) {
    ScreenFrame("NextAuth") {
        Text("Shows the codes for logging in to your accounts. They are kept in an encrypted vault, which is yours.")
        Button(onCreate, Modifier.fillMaxWidth()) { Text("Create a vault") }
        OutlinedButton(onNextcloud, Modifier.fillMaxWidth()) { Text("Open a vault from Nextcloud") }
        OutlinedButton(onFile, Modifier.fillMaxWidth()) { Text("Open a vault from a file") }
    }
}
