package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.decode
import app.keemobile.kotpass.database.encode
import app.keemobile.kotpass.errors.CryptoError
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultCodec
import java.io.ByteArrayOutputStream

/** Reads KDBX 3 and 4 files with kotpass, and writes KDBX 4.1. */
class KdbxVaultCodec : VaultCodec {
    override fun decode(file: ByteArray, hash: PassphraseHash): DecodeResult {
        val header = KdbxHeader(file)
        return when {
            header.version !in SUPPORTED_VERSIONS -> DecodeResult.Failed(DecodeProblem.UNKNOWN_FORMAT)
            header.isDamaged() -> DecodeResult.Failed(DecodeProblem.DAMAGED)
            header.isTooSlow() -> DecodeResult.Failed(DecodeProblem.TOO_SLOW)
            else -> decodeContent(file, hash, header.version == KDBX_3)
        }
    }

    private fun decodeContent(file: ByteArray, hash: PassphraseHash, isKdbx3: Boolean): DecodeResult = try {
        val database = KeePassDatabase.decode(file.inputStream(), credentials(hash))
        DecodeResult.Opened(KdbxReader(database).read(), isOldFormat = isKdbx3)
    } catch (_: CryptoError.InvalidKey) {
        DecodeResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
    } catch (_: OutOfMemoryError) {
        // The key derivation allocates its memory first, so nothing else was started yet.
        DecodeResult.Failed(DecodeProblem.TOO_MUCH_MEMORY)
    } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
        // Depending on the damaged place, kotpass and the libraries below it throw all kinds of exceptions. Only KDBX 4
        // has a checksum of the key. In older files, a wrong one shows itself by content that makes no sense.
        DecodeResult.Failed(if (isKdbx3) DecodeProblem.WRONG_PASSPHRASE else DecodeProblem.DAMAGED)
    }

    override fun encode(vault: Vault, hash: PassphraseHash): ByteArray {
        val file = ByteArrayOutputStream()
        KdbxWriter(vault).write(credentials(hash)).encode(file)
        return file.toByteArray()
    }

    /**
     * The passphrase hash as the content of a key file gives the same key as the passphrase (design.md, D4). kotpass
     * overwrites the array, which is a copy.
     */
    private fun credentials(hash: PassphraseHash) = Credentials.from(hash.toByteArray())

    private companion object {
        val SUPPORTED_VERSIONS = KDBX_3..KDBX_4
    }
}
