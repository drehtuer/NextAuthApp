package de.drehtuer.nextauth.domain.sync

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.deriveKey
import de.drehtuer.nextauth.domain.crypto.encrypt
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.PassphraseRecords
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
 * @property previousHashes the hashes of the passphrases before the current one. They can open the version on the
 * server if it is older than the last change. They are encrypted with a key derived from the current one
 */
data class SyncData(
    val path: RemotePath,
    val etag: String? = null,
    val digest: FileDigest? = null,
    val lastSuccess: Instant? = null,
    val previousHashes: List<Ciphertext> = emptyList(),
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
class SyncRecords(private val store: SyncStore) : PassphraseRecords {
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

    /** Keeps [currentHash] and all before it readable with [newHash], as long as the server may need one of them. */
    override suspend fun add(currentHash: PassphraseHash, newHash: PassphraseHash): Boolean = synchronized(this) {
        val data = store.load()
        if (data?.lastSuccess == null) return true
        val hashes = data.previousHashes(currentHash) + currentHash
        val key = newHash.previousHashKey()
        val added = hashes.map { encrypt(SecretBytes(it.toByteArray()), key) }
        store.save(data.copy(previousHashes = data.previousHashes + added))
    }

    override fun wasUsed(currentHash: PassphraseHash, hash: PassphraseHash): Boolean =
        hash in store.load()?.previousHashes(currentHash).orEmpty()

    override suspend fun keepOnly(hash: PassphraseHash): Unit = synchronized(this) {
        val data = store.load() ?: return
        val key = hash.previousHashKey()
        val kept = data.previousHashes.filter { decrypt(it, key) != null }
        // If saving fails, the rest cannot be read without its passphrase. The next call deletes it.
        if (kept != data.previousHashes) store.save(data.copy(previousHashes = kept))
    }
}

/** The hashes that can be read with [currentHash], the oldest one first. */
internal fun SyncData.previousHashes(currentHash: PassphraseHash): List<PassphraseHash> {
    val key = currentHash.previousHashKey()
    return previousHashes.mapNotNull { decrypt(it, key) }.map { PassphraseHash(it.toByteArray()) }
}

private fun PassphraseHash.previousHashKey() = deriveKey(SecretBytes(toByteArray()), "NextAuth previous passphrase")
