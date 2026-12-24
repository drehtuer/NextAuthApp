package de.drehtuer.nextauth.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.ScannedCode
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.entries.EntryAdding
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Whether the app can use the camera. */
enum class CameraAccess {
    /** The user has not decided yet. */
    OPEN,
    ALLOWED,
    DENIED,

    /** There is none, or it does not work. */
    BROKEN,
}

/** The texts of the QR codes in an image that the user has chosen, or null if it cannot be read. */
typealias PickedImage = suspend () -> List<String>?

/** Why nothing was added. */
sealed interface ScanProblem {
    data class Unusable(val problem: OtpAuthProblem) : ScanProblem

    data object GoogleExport : ScanProblem

    data object NothingInImage : ScanProblem

    data object UnreadableImage : ScanProblem
}

/** Adding an entry from a QR code, in front of the camera or in an image. */
class ScanModel(
    val adding: EntryAdding,
    private val scope: CoroutineScope,
    private val time: TimeSource = TimeSource.Monotonic,
) : ScreenModel {
    /** Whether the user was already asked for the camera on this screen. */
    var hasAskedForCamera = false

    var problem by mutableStateOf<ScanProblem?>(null)
        private set
    private var isReading by mutableStateOf(false)
    override val isBusy: Boolean get() = adding.isBusy || isReading

    /** The QR codes in front of the camera, with their places in its view. */
    var codes by mutableStateOf<List<FoundCode>>(emptyList())
        private set
    private val lastSeen = mutableMapOf<String, TimeMark>()

    /**
     * The camera sees these QR codes [now]. One that it does not recognise for a moment stays, so that the user can tap
     * it. Nothing is added before that.
     */
    fun seen(now: List<FoundCode>) {
        for (code in now) lastSeen[code.text] = time.markNow()
        lastSeen.values.removeAll { it.elapsedNow() > HOLD_TIME }
        val texts = now.map { it.text }.toSet()
        codes = codes.filter { it.text in lastSeen && it.text !in texts } + now
    }

    /** The user has tapped the [code] in the picture of the camera. */
    fun choose(code: FoundCode) {
        if (isBusy) return
        adding.cancel()
        use(listOf(code.text))
    }

    fun read(image: PickedImage) {
        if (isBusy) return
        isReading = true
        adding.cancel()
        scope.launch {
            val texts = image()
            isReading = false
            if (texts == null) problem = ScanProblem.UnreadableImage else use(texts)
        }
    }

    private fun use(texts: List<String>) {
        problem = when (val code = ScannedCode.of(texts)) {
            null -> ScanProblem.NothingInImage
            ScannedCode.GoogleExport -> ScanProblem.GoogleExport
            is ScannedCode.Unusable -> ScanProblem.Unusable(code.problem)
            is ScannedCode.Entry -> {
                adding.add(code.entry)
                null
            }
        }
    }

    private companion object {
        val HOLD_TIME = 700.milliseconds
    }
}
