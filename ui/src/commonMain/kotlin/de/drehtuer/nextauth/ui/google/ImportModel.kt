package de.drehtuer.nextauth.ui.google

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.drehtuer.nextauth.domain.google.ExportReading
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.withEntries
import de.drehtuer.nextauth.ui.ScreenModel
import de.drehtuer.nextauth.ui.common.VaultChange
import de.drehtuer.nextauth.ui.scan.CameraModel
import de.drehtuer.nextauth.ui.scan.ImageReader
import de.drehtuer.nextauth.ui.scan.PickedImage
import de.drehtuer.nextauth.ui.scan.ScanProblem
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the user is asked during an import. */
enum class ImportQuestion {
    /** Whether what was read is given up. */
    STOP,

    /** Whether the entries of the missing codes are left out. */
    WITHOUT_MISSING,
}

/**
 * Importing an export of Google Authenticator: reading its codes, reviewing the entries, and the result.
 *
 * @param texts the QR codes that were already read on another screen
 * @param folder the one for the entries unless another is chosen, or null for the top level
 * @param onImported is called with the folder of the entries after they were saved
 * @param onFinished is called when the user leaves the import
 */
// The parts come from the only place that creates it.
@Suppress("LongParameterList")
class ImportModel(
    private val session: VaultSession,
    private val now: () -> Instant,
    private val scope: CoroutineScope,
    texts: List<String>,
    private val folder: UUID?,
    private val onImported: (UUID?) -> Unit,
    private val onFinished: () -> Unit,
) : ScreenModel,
    ImageReader {
    val camera = CameraModel()
    val change = VaultChange(session, scope)

    var reading by mutableStateOf(ExportReading())
        private set

    /** What is wrong with the last image. */
    var imageProblem by mutableStateOf<ScanProblem?>(null)
        private set

    /** Whether the last code or image added nothing. */
    val hasProblem: Boolean get() = reading.problem != null || imageProblem != null

    /** Whether the user wants to use the camera. */
    var isScanning by mutableStateOf(false)
        private set

    /** The entries to choose from, after the codes were read. */
    var review by mutableStateOf<ImportReview?>(null)
        private set

    /** How many entries were imported, in the end. */
    var imported by mutableStateOf<Int?>(null)
        private set
    var question by mutableStateOf<ImportQuestion?>(null)
    private var isReadingImage by mutableStateOf(false)
    override val isBusy: Boolean get() = change.isBusy || isReadingImage

    init {
        if (texts.isNotEmpty()) use(texts)
    }

    fun scan() {
        isScanning = true
    }

    override fun read(image: PickedImage) {
        if (isBusy || review != null) return
        isReadingImage = true
        scope.launch {
            val texts = image()
            isReadingImage = false
            use(texts.orEmpty())
            imageProblem = when {
                texts == null -> ScanProblem.UnreadableImage
                texts.isEmpty() -> ScanProblem.NothingInImage
                else -> null
            }
        }
    }

    /** Reads QR codes, and goes on with the review after the last one. */
    fun use(texts: List<String>) {
        if (isBusy || review != null) return
        imageProblem = null
        reading = reading.with(texts)
        if (reading.isComplete) goOn()
    }

    /** Shows the entries that were read, although codes may be missing. */
    fun goOn() {
        val export = reading.export ?: return
        question = null
        review = ImportReview(export.entries, session.vault.value, folder)
    }

    fun import() {
        val review = review ?: return
        val entries = review.chosen
        change.save({
            imported = entries.size
            onImported(review.folder)
        }) { it.withEntries(entries, review.folder ?: it.topLevel.id, now()) }
    }

    fun finish() = onFinished()

    /** Nothing is lost once the entries are saved, or if there is nothing to import. */
    override val hasStepBack: Boolean
        get() = imported == null && review?.usable?.isEmpty() != true && (isScanning || reading.export != null)

    override fun stepBack() = when {
        reading.export == null -> isScanning = false
        // The missing codes can still be read.
        review != null && !reading.isComplete -> review = null
        else -> question = ImportQuestion.STOP
    }
}
