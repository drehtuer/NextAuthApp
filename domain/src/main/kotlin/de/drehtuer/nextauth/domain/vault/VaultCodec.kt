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
    data class Opened(val vault: Vault) : DecodeResult

    data class Failed(val problem: DecodeProblem) : DecodeResult
}

enum class DecodeProblem {
    WRONG_PASSPHRASE,
}
