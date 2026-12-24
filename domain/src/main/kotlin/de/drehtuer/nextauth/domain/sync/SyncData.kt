package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import java.security.MessageDigest
import kotlin.time.Instant

/** The SHA-256 of an encrypted vault file. */
@JvmInline
value class FileDigest(val hex: String) {
    companion object {
        fun of(file: ByteArray) = FileDigest(MessageDigest.getInstance("SHA-256").digest(file).toHexString())
    }
}

/**
 * What the phone stores about the synchronisation.
 *
 * @property etag of the last synchronised version, or null if the server did not tell it
 * @property digest of the last synchronised version. If it is not known, both sides have to be merged
 * @property lastSuccess null if the vault was never synchronised
 */
data class SyncData(
    val path: RemotePath,
    val etag: String? = null,
    val digest: FileDigest? = null,
    val lastSuccess: Instant? = null,
)

/** Stores the [SyncData]. Each save is atomic and on the disk when it returns. */
interface SyncStore {
    /** The stored data, or null if there is none or it cannot be read. */
    fun load(): SyncData?

    /** False if this failed. The data is the one from before then. */
    fun save(data: SyncData): Boolean

    fun delete(): Boolean
}

/** Changes the stored data one step after the other, because synchronisation is not the only one that does it. */
class SyncRecords(private val store: SyncStore) {
    fun load(): SyncData? = store.load()

    /** False if this failed, or if there is no data because the user has disconnected. */
    @Synchronized
    fun update(change: (SyncData) -> SyncData): Boolean = store.load()?.let { store.save(change(it)) } ?: false

    /**
     * To be called before an older copy of the vault takes the place of the vault. The older copy would otherwise look
     * like a change that was made after the last synchronisation, and would replace the newer version on the server.
     * False if this failed.
     */
    fun forgetVersion(): Boolean = store.load() == null || update { it.copy(etag = null, digest = null) }
}
