package de.drehtuer.nextauth.domain.google

/** Why a QR code adds nothing to the import. The first one that applies is told. */
enum class ExportProblem {
    /** It belongs to another export, which is not mixed with this one. */
    OTHER_EXPORT,
    ALREADY_READ,

    /** It is something else, or damaged. */
    NOT_AN_EXPORT,
}

/**
 * The state of an import while its QR codes are read.
 *
 * @property export what was read so far, or null if nothing was
 * @property problem what was wrong with the last codes
 */
class ExportReading(val export: CollectedExport? = null, val problem: ExportProblem? = null) {
    val isComplete: Boolean get() = export?.isComplete == true

    /** Adds the QR codes with these [texts], which were read at the same time, for example from several images. */
    fun with(texts: List<String>): ExportReading {
        var export = export
        val problems = mutableSetOf<ExportProblem>()
        for (text in texts) {
            val part = GoogleExportPart.read(text)
            when (val result = part?.let { export?.add(it) ?: PartResult.Added(CollectedExport.of(it)) }) {
                is PartResult.Added -> export = result.export
                PartResult.OtherExport -> problems += ExportProblem.OTHER_EXPORT
                PartResult.AlreadyRead -> problems += ExportProblem.ALREADY_READ
                null -> problems += ExportProblem.NOT_AN_EXPORT
            }
        }
        // If there was a new code, it does not matter what else was seen next to it.
        if (export !== this.export) problems.retainAll(setOf(ExportProblem.OTHER_EXPORT))
        return ExportReading(export, problems.minOrNull())
    }
}
