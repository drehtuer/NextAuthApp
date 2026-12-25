package de.drehtuer.nextauth.ui.sync

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import de.drehtuer.nextauth.ui.common.IconAction

private const val TURN_MILLIS = 2_000
private const val FULL_TURN = 360f

/** Shows how the synchronisation goes, and opens the sheet that says more. */
@Composable
internal fun SyncIcon(model: SyncModel) {
    val status by model.status.collectAsState()
    val look = status.look(model.now())
    val isRunning = look.meaning == SyncMeaning.RUNNING
    IconAction(
        look.icon,
        look.spoken,
        if (isRunning) turning() else Modifier,
        look.meaning.iconColor,
        onClick = model::open,
    )
}

internal val SyncMeaning.iconColor: Color
    @Composable get() = when (this) {
        SyncMeaning.NO_COPY, SyncMeaning.DONE, SyncMeaning.WAITING -> MaterialTheme.colorScheme.onSurfaceVariant
        SyncMeaning.RUNNING -> MaterialTheme.colorScheme.primary
        SyncMeaning.PROBLEM, SyncMeaning.QUESTION -> MaterialTheme.colorScheme.error
    }

/** Turns slowly. It stands still if the user has turned off the animations of the phone. */
@Composable
private fun turning(): Modifier {
    val angle by rememberInfiniteTransition()
        .animateFloat(0f, -FULL_TURN, infiniteRepeatable(tween(TURN_MILLIS, easing = LinearEasing)))
    return Modifier.graphicsLayer { rotationZ = angle }
}
