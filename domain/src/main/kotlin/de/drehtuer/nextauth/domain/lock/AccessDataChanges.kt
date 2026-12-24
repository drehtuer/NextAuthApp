package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.deriveKey
import de.drehtuer.nextauth.domain.crypto.encrypt
import de.drehtuer.nextauth.domain.vault.PassphraseHash

internal fun AccessData.quickUnlock() = QuickUnlock(
    method = method,
    remainingAttempts = QuickUnlock.MAX_ATTEMPTS - failedAttempts,
    passphraseReason = when {
        wrappedKey == null -> PassphraseReason.NEW_BIOMETRIC
        failedAttempts >= QuickUnlock.MAX_ATTEMPTS -> PassphraseReason.TOO_MANY_ATTEMPTS
        else -> null
    },
)

/** With one more failed PIN. The last one deletes the stored hash. */
internal fun AccessData.withFailure(input: QuickUnlockInput): AccessData {
    if (input !is QuickUnlockInput.Pin) return this
    val attempts = failedAttempts + 1
    val isLast = attempts >= QuickUnlock.MAX_ATTEMPTS
    return copy(failedAttempts = attempts, secrets = if (isLast) secrets.map { it.copy(hash = null) } else secrets)
}

/** The access key, or null if [hash] does not belong to the data. */
internal fun AccessData.findAccessKey(hash: PassphraseHash): SecretBytes? =
    secrets.firstNotNullOfOrNull { decrypt(it.accessKey, hash.accessKeyKey()) }

internal fun secretFor(hash: PassphraseHash, accessKey: SecretBytes) = PassphraseSecret(
    accessKey = encrypt(accessKey, hash.accessKeyKey()),
    hash = encrypt(SecretBytes(hash.toByteArray()), accessKey),
)

/** The key that encrypts the access key. */
private fun PassphraseHash.accessKeyKey() = deriveKey(SecretBytes(toByteArray()), "NextAuth access key")
