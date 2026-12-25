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
            parts.first() != START -> DecodeResult.Failed(DecodeProblem.UNKNOWN_FORMAT)
            parts.last() != END -> DecodeResult.Failed(DecodeProblem.DAMAGED)
            parts[2] != hash.toByteArray().toHexString() -> DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
            else -> DecodeResult.Opened(vaults[parts[1].toInt()])
        }
    }

    override fun encode(vault: Vault, hash: PassphraseHash): ByteArray {
        vaults += vault
        return "$START ${vaults.lastIndex} ${hash.toByteArray().toHexString()} $END".encodeToByteArray()
    }

    private companion object {
        const val START = "FAKE"
        const val END = "END"
    }
}
