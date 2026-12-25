package de.drehtuer.nextauth.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.sync.LeftAccess
import de.drehtuer.nextauth.domain.sync.NextcloudConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Ends the connection with Nextcloud after a question. */
class DisconnectModel(private val connection: NextcloudConnection, private val scope: CoroutineScope) {
    val leftAccess: StateFlow<LeftAccess?> = connection.leftAccess
    var isAsking by mutableStateOf(false)
        private set
    var isRunning by mutableStateOf(false)
        private set
    var hasFailed by mutableStateOf(false)
        private set

    fun ask() {
        isAsking = true
    }

    fun cancel() {
        isAsking = false
    }

    fun disconnect() {
        if (isRunning) return
        isAsking = false
        hasFailed = false
        isRunning = true
        scope.launch {
            hasFailed = !connection.disconnect()
            isRunning = false
        }
    }
}
