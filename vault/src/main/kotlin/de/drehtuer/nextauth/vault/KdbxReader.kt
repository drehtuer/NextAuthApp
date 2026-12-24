package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.constants.BasicField
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.header.DatabaseHeader
import app.keemobile.kotpass.database.header.KdfParameters
import app.keemobile.kotpass.database.header.Signature
import app.keemobile.kotpass.database.modifiers.binaries
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.Group
import app.keemobile.kotpass.models.TimeData
import de.drehtuer.nextauth.domain.otp.OtpAuthResult
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.Deletion
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.domain.vault.RecycleBin
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.VaultFolder
import java.util.UUID
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import okio.ByteString

internal const val OTP_FIELD = "otp"
internal const val FAVOURITE_TAG = "Favorite"

/** Translates a KeePass [database] into a [Vault], as described in design.md, D2. */
internal class KdbxReader(private val database: KeePassDatabase) {
    private val meta = database.content.meta
    private val folders = mutableListOf<VaultFolder>()
    private val entries = mutableListOf<VaultEntry>()

    fun read(): Vault {
        readGroup(database.content.group, parent = null)
        // kotpass keeps the attachments of a KDBX 3 file in its settings.
        val settings = meta.copy(headerHash = null, binaries = emptyMap())
        return Vault(
            folders = folders,
            entries = entries,
            recycleBin = readRecycleBin(),
            deletions = database.content.deletedObjects.map { Deletion(it.id, it.deletionTime.toKotlinInstant()) },
            opaque = DatabaseData((database.header as? DatabaseHeader.Ver4x)?.withoutRandomValues(), settings),
        )
    }

    private fun readGroup(group: Group, parent: UUID?) {
        folders += VaultFolder(
            id = group.uuid,
            parent = parent,
            name = group.name,
            created = group.times.instant { creationTime },
            modified = group.times.instant { lastModificationTime },
            moved = group.times.instant { locationChanged },
            previousFolder = group.previousParentGroup,
            opaque = FolderData(
                group.copy(groups = emptyList(), entries = emptyList()),
                meta.customIcons[group.customIconUuid],
            ),
        )
        group.entries.mapTo(entries) { readEntry(it, group.uuid) }
        group.groups.forEach { readGroup(it, group.uuid) }
    }

    private fun readEntry(entry: Entry, folder: UUID) = VaultEntry(
        id = entry.uuid,
        folder = folder,
        content = readContent(entry.copy(history = emptyList())),
        created = entry.times.instant { creationTime },
        moved = entry.times.instant { locationChanged },
        previousFolder = entry.previousParentGroup,
        history = entry.history.map(::readContent),
    )

    private fun readContent(entry: Entry) = EntryContent(
        provider = entry.text(BasicField.Title()),
        account = entry.text(BasicField.UserName()),
        link = entry.text(BasicField.Url()),
        note = entry.text(BasicField.Notes()),
        parameters = entry.otpParameters(),
        favourite = FAVOURITE_TAG in entry.tags,
        modified = entry.times.instant { lastModificationTime },
        opaque = EntryData(
            entry,
            meta.customIcons[entry.customIconUuid],
            entry.binaries.mapNotNull { database.binaries[it.hash] }.associateBy { it.hash },
        ),
    )

    private fun readRecycleBin(): RecycleBin? {
        val folder = folders.find { it.id == meta.recycleBinUuid && it.parent != null } ?: return null
        return RecycleBin(folder.id, (meta.recycleBinChanged ?: java.time.Instant.EPOCH).toKotlinInstant())
    }

    private fun TimeData?.instant(time: TimeData.() -> java.time.Instant?): Instant =
        (this?.time() ?: java.time.Instant.EPOCH).toKotlinInstant()

    private fun DatabaseHeader.Ver4x.withoutRandomValues() = copy(
        // Always the same, but kotpass compares it by identity.
        signature = Signature.Default,
        masterSeed = ByteString.EMPTY,
        encryptionIV = ByteString.EMPTY,
        kdfParameters = when (val parameters = kdfParameters) {
            is KdfParameters.Aes -> parameters.copy(seed = ByteString.EMPTY)
            is KdfParameters.Argon2 -> parameters.copy(salt = ByteString.EMPTY)
        },
    )
}

internal fun Entry.text(field: String): String = fields[field]?.content.orEmpty()

/** The parameters in the field that KeePass apps use for codes, or null if it has none that the app supports. */
internal fun Entry.otpParameters(): OtpParameters? =
    (OtpAuthUri.read(text(OTP_FIELD)) as? OtpAuthResult.Read)?.account?.parameters
