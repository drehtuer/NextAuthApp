package de.drehtuer.nextauth.keystore

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes

/** Encrypts a secret with a key that never leaves the phone. */
interface SecretCipher {
    /** The encrypted [secret]. Creates the key if it is missing. Null if the phone cannot do this now. */
    fun encrypt(secret: SecretBytes): Ciphertext?

    /** The content of [encrypted], or null if the key is missing, or the data is damaged or of another key. */
    fun decrypt(encrypted: Ciphertext): SecretBytes?

    fun delete()
}
