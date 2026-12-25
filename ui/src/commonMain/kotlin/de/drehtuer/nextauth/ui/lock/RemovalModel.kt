package de.drehtuer.nextauth.ui.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.lock.LockController
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.sync.ServerCopyCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The steps of removing the vault from the phone. */
sealed interface RemovalStep {
    /** @property serverCopy what remains on Nextcloud */
    data class Warning(val serverCopy: ServerCopy) : RemovalStep

    data object Confirmation : RemovalStep

    data object Running : RemovalStep

    data object Failed : RemovalStep
}

class RemovalModel(
    private val lock: LockController,
    private val serverCopy: ServerCopyCheck,
    private val scope: CoroutineScope,
) {
    /** The current step, or null if the user does not want to remove the vault. */
    var step by mutableStateOf<RemovalStep?>(null)
        private set

    fun ask() {
        scope.launch { step = RemovalStep.Warning(serverCopy.check()) }
    }

    fun confirmWarning() {
        step = RemovalStep.Confirmation
    }

    fun cancel() {
        step = null
    }

    fun remove() {
        if (step == RemovalStep.Running) return
        step = RemovalStep.Running
        scope.launch { step = if (lock.remove()) null else RemovalStep.Failed }
    }
}
