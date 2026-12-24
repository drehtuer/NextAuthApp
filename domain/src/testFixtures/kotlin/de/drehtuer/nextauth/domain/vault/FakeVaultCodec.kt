package de.drehtuer.nextauth.domain.vault

/** Keeps the vaults in memory. The files only contain the number of the vault and the hash that opens it. */
class FakeVaultCodec : VaultCodec {
    private val vaults = mutableListOf<Vault>()

    override fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult {
        val (number, savedHash) = file.decodeToString().split(' ')
        return when (savedHash) {
            hash.toByteArray().toHexString() -> DecodeResult.Opened(vaults[number.toInt()])
            else -> DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
        }
    }

    override fun encode(vault: Vault, hash: PassphraseHash): ByteArray {
        vaults += vault
        return "${vaults.lastIndex} ${hash.toByteArray().toHexString()}".encodeToByteArray()
    }
}
