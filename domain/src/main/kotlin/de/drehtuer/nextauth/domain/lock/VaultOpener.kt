package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.sync.SyncRecords
import de.drehtuer.nextauth.domain.vault.CombinedPassphraseRecords
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore

sealed interface OpenResult {
    data class Opened(val session: VaultSession) : OpenResult

    data class Failed(val problem: DecodeProblem) : OpenResult
}

/** Opens the vault on the phone, and brings the stored data in line with the passphrase that opened it. */
class VaultOpener(private val store: VaultStore, private val access: VaultAccess, private val sync: SyncRecords) {
    private val records = CombinedPassphraseRecords(access, sync)

    /** Opens the vault with the hash of the entered passphrase. */
    suspend fun open(hash: PassphraseHash): OpenResult = open(listOf(hash))

    /**
     * Opens the vault with one of the [hashes] of [AccessResult.Accepted]. If a change of the passphrase was
     * interrupted, only trying shows whether the vault has the old or the new one.
     */
    suspend fun open(hashes: List<PassphraseHash>): OpenResult {
        var result: OpenResult = wrongPassphrase
        for (hash in hashes) {
            result = tryToOpen(hash)
            if (result != wrongPassphrase) break
        }
        return result
    }

    private suspend fun tryToOpen(hash: PassphraseHash): OpenResult = when (val result = store.open(hash)) {
        is DecodeResult.Failed -> OpenResult.Failed(result.problem)
        is DecodeResult.Opened -> OpenResult.Opened(opened(result.vault, hash))
    }

    /** The session for the [vault] on the phone, which was just opened or stored with [hash]. */
    internal suspend fun opened(vault: Vault, hash: PassphraseHash): VaultSession {
        access.vaultOpened(hash)
        sync.keepOnly(hash)
        return VaultSession(vault, hash, store, records)
    }

    private companion object {
        val wrongPassphrase = OpenResult.Failed(DecodeProblem.WRONG_PASSPHRASE)
    }
}
