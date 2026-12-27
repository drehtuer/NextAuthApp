package de.drehtuer.nextauth.domain.vault

/**
 * Translates between a KeePass file and a [Vault]. Each call derives the key again, which takes about a second and at
 * least 64 MiB. Never call it on the main thread, and never twice at the same time.
 */
interface VaultCodec {
    fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult

    fun encode(vault: Vault, hash: PassphraseHash): ByteArray
}

sealed interface DecodeResult {
    /** @property isOldFormat whether the file is older than KDBX 4, so that the phone does not keep it as it is */
    data class Opened(val vault: Vault, val isOldFormat: Boolean = false) : DecodeResult

    data class Failed(val problem: DecodeProblem) : DecodeResult
}

/** Why a file cannot be opened. */
enum class DecodeProblem {
    /** Or the file needs a key file or hardware key in addition. The file does not say which of them it is. */
    WRONG_PASSPHRASE,

    /** It is not a KeePass file, or one of an unknown version. */
    UNKNOWN_FORMAT,

    DAMAGED,

    /** Its key derivation needs more memory than the app can get. */
    TOO_MUCH_MEMORY,

    /** Its key derivation would take so long that it blocks the app. */
    TOO_SLOW,
}
