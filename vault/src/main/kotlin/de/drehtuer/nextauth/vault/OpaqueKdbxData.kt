package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.header.DatabaseHeader
import app.keemobile.kotpass.models.BinaryData
import app.keemobile.kotpass.models.CustomIcon
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import app.keemobile.kotpass.models.Group
import app.keemobile.kotpass.models.Meta
import de.drehtuer.nextauth.domain.vault.OpaqueData
import okio.ByteString

/** The settings of a file, and the [header] of a KDBX 4 file without its random values, which change with each save. */
internal data class DatabaseData(val header: DatabaseHeader.Ver4x?, val meta: Meta) : OpaqueData {
    override fun toString(): String = "DatabaseData(hidden)"
}

/** A [group] as it was read, without its content, and with the picture of its icon. */
internal data class FolderData(val group: Group, val icon: CustomIcon?) : OpaqueData {
    override fun toString(): String = "FolderData(hidden)"
}

/** An [entry] as it was read, without its history, and with the content of its attachments and icon. */
internal class EntryData(val entry: Entry, val icon: CustomIcon?, val attachments: Map<ByteString, BinaryData>) :
    OpaqueData {
    override fun equals(other: Any?): Boolean = other is EntryData && comparable() == other.comparable()

    override fun hashCode(): Int = entry.uuid.hashCode()

    override fun toString(): String = "EntryData(hidden)"

    /** kotpass compares protected values with their random salt. The keys of the attachments are their hashes. */
    private fun comparable(): List<Any?> = listOf(
        entry.copy(fields = EntryFields.of()),
        entry.fields.map { (name, value) -> Triple(name, value.content, value is EntryValue.Encrypted) },
        icon,
        attachments.keys,
    )
}
