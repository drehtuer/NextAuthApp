package de.drehtuer.nextauth.domain.google

/** What happened to a QR code that was read for an export. */
sealed interface PartResult {
    data class Added(val export: CollectedExport) : PartResult

    data object AlreadyRead : PartResult

    /** It belongs to another export, which is not mixed with this one. */
    data object OtherExport : PartResult
}

/** The QR codes of one export that were read so far, in any order. */
class CollectedExport private constructor(private val parts: List<GoogleExportPart>) {
    /** How many QR codes the export has. */
    val count: Int get() = parts.first().count

    /** How many of them were read. */
    val read: Int get() = parts.size
    val isComplete: Boolean get() = read == count

    /** The entries of all codes that were read, in the order of the export. */
    val entries: List<ExportedEntry> get() = parts.sortedBy { it.index }.flatMap { it.entries }

    fun add(part: GoogleExportPart): PartResult = when {
        part.export != parts.first().export || part.count != count -> PartResult.OtherExport
        parts.any { it.index == part.index } -> PartResult.AlreadyRead
        else -> PartResult.Added(CollectedExport(parts + part))
    }

    companion object {
        /** Begins with the first QR code, which can be any of the export. */
        fun of(part: GoogleExportPart) = CollectedExport(listOf(part))
    }
}
