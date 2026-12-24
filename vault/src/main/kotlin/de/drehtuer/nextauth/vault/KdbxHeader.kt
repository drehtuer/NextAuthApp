package de.drehtuer.nextauth.vault

import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

internal const val KDBX_3 = 3
internal const val KDBX_4 = 4

/** What has to be known about the header of [file] before the key is derived. */
internal class KdbxHeader(private val file: ByteArray) {
    /** The major version, or null if the file is not a KeePass file. */
    val version: Int? = if (file.size < VERSION_END) null else readVersion()

    /**
     * Whether the header of a KDBX 4 file differs from its checksum. kotpass checks this too, but only after it derived
     * the key. With a damaged number of iterations, that would never end. Older files have no such checksum.
     */
    fun isDamaged(): Boolean {
        if (version != KDBX_4) return false
        val size = findEnd() ?: return true
        val checksum = file.copyOfRange(size, size + CHECKSUM_SIZE)
        return !MessageDigest.getInstance("SHA-256").digest(file.copyOf(size)).contentEquals(checksum)
    }

    private fun readVersion(): Int? {
        val buffer = buffer()
        val isKeePass = buffer.getInt() == SIGNATURE && buffer.getInt() == KDBX_SIGNATURE
        buffer.getShort() // The minor version. Files with a newer one can be read too.
        return buffer.getShort().toInt().takeIf { isKeePass }
    }

    /** The position behind the last header field, or null if the file ends before. */
    private fun findEnd(): Int? = try {
        val buffer = buffer().position(VERSION_END)
        do {
            val field = buffer.get()
            val length = buffer.getInt()
            buffer.get(ByteArray(length.coerceIn(0, buffer.remaining() + 1)))
        } while (field != LAST_FIELD)
        buffer.position().takeIf { buffer.remaining() >= CHECKSUM_SIZE }
    } catch (_: BufferUnderflowException) {
        null
    }

    private fun buffer(): ByteBuffer = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)

    private companion object {
        const val SIGNATURE = 0x9AA2D903.toInt()
        const val KDBX_SIGNATURE = 0xB54BFB67.toInt()
        const val VERSION_END = 12
        const val LAST_FIELD: Byte = 0
        const val CHECKSUM_SIZE = 32
    }
}
