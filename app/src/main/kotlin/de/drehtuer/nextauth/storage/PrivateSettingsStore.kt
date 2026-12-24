package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.settings.SettingsStore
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
}

private fun DataInputStream.readSettings(): Settings {
    val lockTime = readUTF()
    return Settings(LockTime.entries.find { it.name == lockTime } ?: throw damaged(), readBoolean())
}
