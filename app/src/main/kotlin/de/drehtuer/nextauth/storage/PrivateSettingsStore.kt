package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.settings.SettingsStore
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.FolderOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** The settings in [directory], the app's private storage. */
class PrivateSettingsStore(directory: File, operations: FileOperations = StorageOperations) : SettingsStore {
    private val value =
        StoredValue(directory, "settings", operations, DataOutputStream::writeSettings, DataInputStream::readSettings)

    override fun load(): Settings? = value.load()

    override fun save(settings: Settings): Boolean = value.save(settings)

    override fun delete(): Boolean = value.delete()
}

private fun DataOutputStream.writeSettings(settings: Settings) {
    writeUTF(settings.lockTime.name)
    writeBoolean(settings.isQuickUnlockChosen)
    settings.sortOrder.run {
        writeUTF(entries.name)
        writeBoolean(areEntriesDescending)
        writeUTF(folders.name)
        writeBoolean(areFoldersDescending)
    }
}

private fun DataInputStream.readSettings(): Settings {
    val lockTime = readNamed(LockTime.entries)
    val isQuickUnlockChosen = readBoolean()
    // The settings of the first versions end here.
    val sortOrder = if (available() == 0) SortOrder() else readSortOrder()
    return Settings(lockTime, isQuickUnlockChosen, sortOrder)
}

private fun DataInputStream.readSortOrder() =
    SortOrder(readNamed(EntryOrder.entries), readBoolean(), readNamed(FolderOrder.entries), readBoolean())

private fun <T : Enum<T>> DataInputStream.readNamed(values: List<T>): T {
    val name = readUTF()
    return values.find { it.name == name } ?: throw damaged()
}
