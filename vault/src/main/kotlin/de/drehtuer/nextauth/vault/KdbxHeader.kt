package de.drehtuer.nextauth.vault

import java.security.MessageDigest

internal const val KDBX_3 = 3
internal const val KDBX_4 = 4

private const val MEBIBYTE = 1UL shl 20

/** In MiB times iterations. A new vault has 128, which takes one second on the Pixel 10a. */
private const val MAX_ARGON2_WORK = 4096UL

/** The most iterations of Argon2 with which the app opens a file that needs [memory] bytes. */
internal fun maxArgon2Iterations(memory: ULong): ULong =
    MAX_ARGON2_WORK / (memory / MEBIBYTE).coerceIn(1UL, MAX_ARGON2_WORK)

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

    /**
     * Whether deriving the key would take about half a minute or longer on the phone. Everyone who can replace the file
     * can ask for this, because no passphrase is needed to write a header with a checksum. Deriving cannot be stopped.
     */
    fun isTooSlow(): Boolean = buffer().position(VERSION_END).readFields(hasShortSizes = version == KDBX_3).any {
        when (version) {
            KDBX_3 -> it.number == ROUNDS_FIELD && it.content.toNumber() > MAX_AES_ROUNDS
            else -> it.number == DERIVATION_FIELD && isTooSlow(it.namedNumbers())
        }
    }

    /** If a value is there several times, the largest counts, so that it does not matter which one is used later. */
    private fun isTooSlow(derivation: List<Pair<String, ULong>>): Boolean {
        fun largest(name: String) = derivation.filter { it.first == name }.maxOfOrNull { it.second } ?: 0UL
        return largest("R") > MAX_AES_ROUNDS || largest("I") > maxArgon2Iterations(largest("M"))
    }

    private fun readVersion(): Int? {
        val buffer = buffer()
        val isKeePass = buffer.getInt() == SIGNATURE && buffer.getInt() == KDBX_SIGNATURE
        buffer.getShort() // The minor version. Files with a newer one can be read too.
        return buffer.getShort().toInt().takeIf { isKeePass }
    }

    /** The position behind the last header field, or null if the file ends before. */
    private fun findEnd(): Int? {
        val buffer = buffer().position(VERSION_END)
        val isComplete = buffer.readFields(hasShortSizes = false).any { it.number == LAST_FIELD }
        return buffer.position().takeIf { isComplete && buffer.remaining() >= CHECKSUM_SIZE }
    }

    private fun buffer() = file.littleEndian()

    private companion object {
        const val SIGNATURE = 0x9AA2D903.toInt()
        const val KDBX_SIGNATURE = 0xB54BFB67.toInt()
        const val VERSION_END = 12
        const val CHECKSUM_SIZE = 32
        const val ROUNDS_FIELD: Byte = 6
        const val DERIVATION_FIELD: Byte = 11
        const val MAX_AES_ROUNDS = 200_000_000UL
    }
}
