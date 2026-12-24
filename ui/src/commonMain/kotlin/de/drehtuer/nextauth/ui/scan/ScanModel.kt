package de.drehtuer.nextauth.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.qr.ScannedCode
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.entries.EntryAdding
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
class ScanModel(val adding: EntryAdding, private val scope: CoroutineScope) : ScreenModel {
    /** Whether the user was already asked for the camera on this screen. */
    var hasAskedForCamera = false

    var problem by mutableStateOf<ScanProblem?>(null)
        private set
    private var isReading by mutableStateOf(false)
    override val isBusy: Boolean get() = adding.isBusy || isReading

    /** What the camera has seen last. It sees the same code many times, which must not ask the user again and again. */
    private var lastSeen = emptyList<String>()

    /** The camera sees the QR codes with these [texts]. */
    fun seen(texts: List<String>) {
        val isWaiting = isBusy || adding.duplicate != null || adding.failure != null
        if (texts.isEmpty() || isWaiting || texts == lastSeen) return
        lastSeen = texts
        use(texts)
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
}
