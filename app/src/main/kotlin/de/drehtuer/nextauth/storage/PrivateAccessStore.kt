package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.lock.AccessData
import de.drehtuer.nextauth.domain.lock.AccessStore
import de.drehtuer.nextauth.domain.lock.PassphraseSecret
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** The data for quick unlock in [directory], the app's private storage. All secrets in it are encrypted. */
class PrivateAccessStore(directory: File, operations: FileOperations = StorageOperations) : AccessStore {
    private val value =
        StoredValue(directory, "access", operations, DataOutputStream::writeAccessData, DataInputStream::readAccessData)

    override fun load(): AccessData? = value.load()

    override fun save(data: AccessData): Boolean = value.save(data)

    override fun delete(): Boolean = value.delete()
}

private fun DataOutputStream.writeAccessData(data: AccessData) {
    writeUTF(data.method.name)
    writeInt(data.failedAttempts)
    writeCiphertext(data.wrappedKey)
    writeInt(data.secrets.size)
    for (secret in data.secrets) {
        writeCiphertext(secret.accessKey)
        writeCiphertext(secret.hash)
    }
}

private fun DataInputStream.readAccessData(): AccessData {
    val name = readUTF()
    val method = QuickUnlockMethod.entries.find { it.name == name } ?: throw damaged()
    val failedAttempts = readInt()
    ensure(failedAttempts >= 0)
    val wrappedKey = readCiphertext()
    val secrets = List(readSize()) { PassphraseSecret(readCiphertext() ?: throw damaged(), readCiphertext()) }
    return AccessData(method, wrappedKey, secrets, failedAttempts)
}
