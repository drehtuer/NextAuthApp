package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.deriveKey
import de.drehtuer.nextauth.domain.crypto.encrypt
import de.drehtuer.nextauth.domain.crypto.randomSecret

/** Keeps the data in memory. While [fails] is set, nothing can be saved or deleted. */
class FakeAccessStore(var data: AccessData? = null) : AccessStore {
    var fails = false

    override fun load() = data

    override fun save(data: AccessData): Boolean {
        if (!fails) this.data = data
        return !fails
    }

    override fun delete(): Boolean {
        if (!fails) data = null
        return !fails
    }
}

/** Behaves like the keys in the Keystore, with keys in memory. While [failure] is set, every use fails with it. */
class FakeQuickUnlockKeys : QuickUnlockKeys {
    private val keys = mutableMapOf<QuickUnlockMethod, SecretBytes>()
    var failure: KeyFailure? = null

    /** What happens after the user has entered something and before it is checked. */
    var beforeUnwrap: () -> Unit = {}

    val methods: Set<QuickUnlockMethod> get() = keys.keys

    override suspend fun wrap(accessKey: SecretBytes, input: QuickUnlockInput): KeyResult<Ciphertext> {
        failure?.let { return KeyResult.Failure(it) }
        val key = keys.getOrPut(input.method) { randomSecret() }
        return KeyResult.Success(encrypt(accessKey, deriveKey(key, input.text())))
    }

    override suspend fun unwrap(wrappedKey: Ciphertext, input: QuickUnlockInput): KeyResult<SecretBytes> {
        beforeUnwrap()
        val key = keys[input.method]
        val accessKey = key?.let { decrypt(wrappedKey, deriveKey(it, input.text())) }
        val reason = failure ?: if (key == null) KeyFailure.NOT_AVAILABLE else KeyFailure.REJECTED
        return if (accessKey == null || failure != null) KeyResult.Failure(reason) else KeyResult.Success(accessKey)
    }

    override fun delete(method: QuickUnlockMethod) {
        keys.remove(method)
    }

    private fun QuickUnlockInput.text() = if (this is QuickUnlockInput.Pin) digits else "fingerprint"
}
