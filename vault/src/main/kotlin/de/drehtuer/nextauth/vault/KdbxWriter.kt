package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.header.DatabaseHeader
import app.keemobile.kotpass.database.header.DatabaseInnerHeader
import app.keemobile.kotpass.database.header.KdfParameters
import app.keemobile.kotpass.database.modifiers.modifyBinaries
import app.keemobile.kotpass.models.CustomIcon
import app.keemobile.kotpass.models.DatabaseContent
import app.keemobile.kotpass.models.DeletedObject
import app.keemobile.kotpass.models.FormatVersion
import app.keemobile.kotpass.models.Group
import app.keemobile.kotpass.models.Meta
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import java.util.UUID
import kotlin.time.toJavaInstant

/**
 * Translates a [vault] into a KeePass database, the reverse of [KdbxReader]. What the app does not interpret is taken
 * from the opaque data, and only what differs from it is changed.
 */
internal class KdbxWriter(private val vault: Vault) {
    private val data = vault.opaque as? DatabaseData
    private val foldersByParent = vault.folders.groupBy { it.parent }
    private val entriesByFolder = vault.entries.groupBy { it.folder }

    fun write(credentials: Credentials): KeePassDatabase {
        val content = DatabaseContent(
            meta = writeMeta(),
            group = writeGroup(vault.topLevel),
            deletedObjects = vault.deletions.map { DeletedObject(it.id, it.time.toJavaInstant()) },
        )
        val attachments = entryData().flatMap { it.attachments.entries }.associate { it.toPair() }
        // kotpass replaces all random values when it encodes the database.
        return KeePassDatabase.Ver4x(credentials, writeHeader(), content, DatabaseInnerHeader.create())
            .modifyBinaries { attachments }
    }

    /** At least KDBX 4.1, because older versions cannot store the previous folder. */
    private fun writeHeader(): DatabaseHeader.Ver4x {
        val header = data?.header ?: newHeader()
        return header.copy(
            version = FormatVersion(MAJOR_VERSION, maxOf(header.version.minor, MINOR_VERSION)),
            kdfParameters = strengthen(header.kdfParameters),
        )
    }

    /**
     * At least as much memory and work as for a new vault. AES needs no memory, so it is replaced. Rounding up must not
     * lead to a file that the app no longer opens.
     */
    private fun strengthen(derivation: KdfParameters): KdfParameters {
        if (derivation !is KdfParameters.Argon2) return newHeader().kdfParameters
        val memory = maxOf(derivation.memory, MEMORY)
        val work = maxOf(derivation.memory * derivation.iterations, MEMORY * ITERATIONS)
        val iterations = (work + memory - 1UL) / memory
        return derivation.copy(memory = memory, iterations = minOf(iterations, maxArgon2Iterations(memory)))
    }

    private fun newHeader(): DatabaseHeader.Ver4x {
        val header = DatabaseHeader.Ver4x.create()
        val argon2 = KdfParameters.Argon2.default((header.kdfParameters as KdfParameters.Argon2).salt).copy(
            variant = KdfParameters.Argon2.Variant.Argon2id,
            memory = MEMORY,
            iterations = ITERATIONS,
            parallelism = PARALLELISM,
        )
        return header.copy(kdfParameters = argon2)
    }

    private fun writeMeta(): Meta {
        val meta = data?.meta ?: Meta(generator = APP_NAME, name = APP_NAME, recycleBinEnabled = true)
        val icons = meta.customIcons + usedIcons().filterKeys { it !in meta.customIcons }
        val bin = vault.recycleBin ?: return meta.copy(customIcons = icons)
        return meta.copy(
            customIcons = icons,
            recycleBinEnabled = meta.recycleBinEnabled || bin.folder != meta.recycleBinUuid,
            recycleBinUuid = bin.folder,
            recycleBinChanged = bin.since.toJavaInstant(),
        )
    }

    private fun usedIcons(): Map<UUID, CustomIcon> {
        val ofFolders = vault.folders.mapNotNull { it.opaque as? FolderData }.map { it.group.customIconUuid to it.icon }
        val ofEntries = entryData().map { it.entry.customIconUuid to it.icon }
        return buildMap {
            for ((id, icon) in ofFolders + ofEntries) if (id != null && icon != null) put(id, icon)
        }
    }

    private fun entryData(): List<EntryData> =
        vault.entries.flatMap { it.history + it.content }.mapNotNull { it.opaque as? EntryData }

    private fun writeGroup(folder: VaultFolder): Group {
        val group = (folder.opaque as? FolderData)?.group ?: newGroup(folder)
        return group.copy(
            uuid = folder.id,
            name = folder.name,
            times = group.times.with(folder.created, folder.modified, folder.moved),
            previousParentGroup = folder.previousFolder,
            groups = foldersByParent[folder.id].orEmpty().map(::writeGroup),
            entries = entriesByFolder[folder.id].orEmpty().map(::writeEntry),
        )
    }

    private fun newGroup(folder: VaultFolder): Group = when (folder.id) {
        vault.recycleBin?.folder -> Group.createRecycleBin(folder.name).copy(uuid = folder.id, times = null)
        else -> Group(folder.id, folder.name, times = null)
    }

    private companion object {
        const val APP_NAME = "NextAuth"
        const val MAJOR_VERSION: Short = 4
        const val MINOR_VERSION: Short = 1

        /** Measured on the Pixel 10a so that opening takes about one second (design.md, D3). */
        const val MEMORY = 64UL * 1024UL * 1024UL
        const val ITERATIONS = 2UL
        const val PARALLELISM = 2U
    }
}
