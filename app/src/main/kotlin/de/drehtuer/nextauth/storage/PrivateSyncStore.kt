package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.FileDigest
import de.drehtuer.nextauth.domain.sync.SyncData
import de.drehtuer.nextauth.domain.sync.SyncStore
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.time.Instant

/** The data about the synchronisation in [directory], the app's private storage. */
class PrivateSyncStore(directory: File, operations: FileOperations = StorageOperations) : SyncStore {
    private val value =
        StoredValue(directory, "sync", operations, DataOutputStream::writeSyncData, DataInputStream::readSyncData)

    override fun load(): SyncData? = value.load()

    override fun save(data: SyncData): Boolean = value.save(data)

    override fun delete(): Boolean = value.delete()
}

private fun DataOutputStream.writeSyncData(data: SyncData) {
    writeUTF(data.path.toString())
    writeOptional(data.etag) { writeUTF(it) }
    writeOptional(data.digest) { writeUTF(it.hex) }
    writeOptional(data.lastSuccess) {
        writeLong(it.epochSeconds)
        writeInt(it.nanosecondsOfSecond)
    }
    writeInt(data.previousHashes.size)
    data.previousHashes.forEach(::writeCiphertext)
}

private fun DataInputStream.readSyncData() = SyncData(
    path = RemotePath.parse(readUTF()) ?: throw damaged(),
    etag = readOptional { readUTF() },
    digest = readOptional { FileDigest(readUTF()) },
    lastSuccess = readOptional { Instant.fromEpochSeconds(readLong(), readInt()) },
    previousHashes = List(readSize()) { readCiphertext() ?: throw damaged() },
)

private fun <T : Any> DataOutputStream.writeOptional(value: T?, write: (T) -> Unit) {
    writeBoolean(value != null)
    value?.let(write)
}

private fun <T : Any> DataInputStream.readOptional(read: () -> T): T? = if (readBoolean()) read() else null
