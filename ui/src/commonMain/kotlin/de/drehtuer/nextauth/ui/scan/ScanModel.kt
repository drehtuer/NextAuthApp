package de.drehtuer.nextauth.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.ScannedCode
import de.drehtuer.nextauth.domain.vault.isWebAddress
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

/** Why nothing was added. */
sealed interface ScanProblem {
    /** @property isWebAddress whether the code only leads to a website, which is a hint for the user */
    data class Unusable(val problem: OtpAuthProblem, val isWebAddress: Boolean = false) : ScanProblem

    data object NothingInImage : ScanProblem

    data object UnreadableImage : ScanProblem
}

/**
 * Adding an entry from a QR code, in front of the camera or in an image.
 *
 * @param onExport is called with the codes of an export, which has a screen of its own
 */
class ScanModel(
    val adding: EntryAdding,
    private val scope: CoroutineScope,
    private val onExport: (List<String>) -> Unit,
) : ScreenModel,
    ImageReader {
    val camera = CameraModel()

    var problem by mutableStateOf<ScanProblem?>(null)
        private set

    /** Whether the [problem] is an image without any code, so that the user needs another one. */
    val isImageUnusable: Boolean
        get() = problem == ScanProblem.NothingInImage || problem == ScanProblem.UnreadableImage
    private var isReading by mutableStateOf(false)
    override val isBusy: Boolean get() = adding.isBusy || isReading

    /** The user has tapped the [code] in the picture of the camera. */
    fun choose(code: FoundCode) {
        if (isBusy) return
        adding.cancel()
        use(listOf(code.text))
    }

    override fun read(image: PickedImage) {
        if (isBusy) return
        isReading = true
        problem = null
        adding.cancel()
        scope.launch {
            val texts = image()
            isReading = false
            if (texts == null) problem = ScanProblem.UnreadableImage else use(texts)
        }
    }

    fun forgetProblem() {
        problem = null
    }

    private fun use(texts: List<String>) {
        problem = when (val code = ScannedCode.of(texts)) {
            null -> ScanProblem.NothingInImage
            is ScannedCode.GoogleExport -> {
                onExport(code.texts)
                null
            }
            is ScannedCode.Unusable -> ScanProblem.Unusable(code.problem, texts.any(::isWebAddress))
            is ScannedCode.Entry -> {
                adding.add(code.entry)
                null
            }
        }
    }
}
