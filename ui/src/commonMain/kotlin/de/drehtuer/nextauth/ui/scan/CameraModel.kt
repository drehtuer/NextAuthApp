package de.drehtuer.nextauth.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.qr.FoundCode
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The QR codes that the camera of a screen sees. */
class CameraModel(private val time: TimeSource = TimeSource.Monotonic) {
    /** Whether the user was already asked for the camera on this screen. */
    var hasAsked = false

    /** The QR codes in front of the camera, with their places in its view. */
    var codes by mutableStateOf<List<FoundCode>>(emptyList())
        private set
    private val lastSeen = mutableMapOf<String, TimeMark>()

    /**
     * The camera sees these QR codes [now]. One that it does not recognise for a moment stays, so that the user can tap
     * it. Nothing is used before that.
     */
    fun seen(now: List<FoundCode>) {
        for (code in now) lastSeen[code.text] = time.markNow()
        lastSeen.values.removeAll { it.elapsedNow() > HOLD_TIME }
        val texts = now.map { it.text }.toSet()
        codes = codes.filter { it.text in lastSeen && it.text !in texts } + now
    }

    private companion object {
        val HOLD_TIME = 700.milliseconds
    }
}
