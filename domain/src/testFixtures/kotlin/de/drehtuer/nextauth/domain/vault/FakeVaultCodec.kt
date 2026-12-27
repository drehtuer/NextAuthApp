package de.drehtuer.nextauth.domain.vault

/** Keeps the vaults in memory. The files only contain the number of the vault and the hash that opens it. */
class FakeVaultCodec : VaultCodec {
    private val vaults = mutableListOf<Vault>()

    /** Why no file can be decoded, if this is set. */
    var failure: DecodeProblem? = null

    override fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult {
        failure?.let { return DecodeResult.Failed(it) }
        val parts = file.decodeToString().split(' ')
        return when {
            parts.first() !in listOf(START, OLD_START) -> DecodeResult.Failed(DecodeProblem.UNKNOWN_FORMAT)
            parts.last() != END -> DecodeResult.Failed(DecodeProblem.DAMAGED)
            parts[2] != hash.toByteArray().toHexString() -> DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
            else -> DecodeResult.Opened(vaults[parts[1].toInt()], isOldFormat = parts.first() == OLD_START)
        }
    }

    override fun encode(vault: Vault, hash: PassphraseHash): ByteArray {
        vaults += vault
        return "$START ${vaults.lastIndex} ${hash.toByteArray().toHexString()} $END".encodeToByteArray()
    }

    /** A file of another app that is older than KDBX 4. */
    fun encodeOld(vault: Vault, hash: PassphraseHash): ByteArray =
        encode(vault, hash).decodeToString().replaceFirst(START, OLD_START).encodeToByteArray()

    private companion object {
        const val START = "FAKE"
        const val OLD_START = "OLD"
        const val END = "END"
    }
}
