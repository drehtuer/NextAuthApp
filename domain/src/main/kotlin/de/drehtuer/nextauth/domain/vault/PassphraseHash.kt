package de.drehtuer.nextauth.domain.vault

import java.security.MessageDigest

/**
 * The SHA-256 of a passphrase, which KeePass derives the key of the file from. It opens the vault like the passphrase,
 * so it is as secret, and the text form does not contain it.
 */
class PassphraseHash(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    init {
        require(bytes.size == SIZE) { "The hash has ${bytes.size} bytes" }
    }

    fun toByteArray(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean = other is PassphraseHash && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "PassphraseHash(hidden)"

    companion object {
        const val SIZE = 32

        fun of(passphrase: String): PassphraseHash =
            PassphraseHash(MessageDigest.getInstance("SHA-256").digest(passphrase.encodeToByteArray()))
    }
}
