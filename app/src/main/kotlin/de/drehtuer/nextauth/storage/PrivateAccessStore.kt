package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.lock.AccessData
import de.drehtuer.nextauth.domain.lock.AccessStore
import de.drehtuer.nextauth.domain.lock.PassphraseSecret
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/** The data for quick unlock in [directory], the app's private storage. All secrets in it are encrypted. */
class PrivateAccessStore(private val directory: File, private val operations: FileOperations = StorageOperations) :
    AccessStore {
    private val file = directory.resolve("access")
    private val temporary = directory.resolve("access.new")

    override fun load(): AccessData? = try {
        readAccessData(file.readBytes())
    } catch (_: IOException) {
        null
    }

    override fun save(data: AccessData): Boolean = succeeds {
        operations.replace(file, temporary, data.toBytes())
        operations.flush(directory)
    }

    override fun delete(): Boolean = succeeds {
        operations.delete(temporary)
        operations.delete(file)
        operations.flush(directory)
    }

    private fun succeeds(action: () -> Unit): Boolean = try {
        action()
        true
    } catch (_: IOException) {
        false
    }
}

private const val FORMAT = 1

/** Far more than any encrypted key or hash needs. Keeps damaged data from filling the memory. */
private const val MAX_SIZE = 1024

private fun AccessData.toBytes(): ByteArray {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { output ->
        output.writeByte(FORMAT)
        output.writeUTF(method.name)
        output.writeInt(failedAttempts)
        output.writeCiphertext(wrappedKey)
        output.writeInt(secrets.size)
        for (secret in secrets) {
            output.writeCiphertext(secret.accessKey)
            output.writeCiphertext(secret.hash)
        }
    }
    return bytes.toByteArray()
}

private fun readAccessData(bytes: ByteArray): AccessData = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
    ensure(input.readByte().toInt() == FORMAT)
    val name = input.readUTF()
    val method = QuickUnlockMethod.entries.find { it.name == name } ?: throw damaged()
    val failedAttempts = input.readInt()
    ensure(failedAttempts >= 0)
    val wrappedKey = input.readCiphertext()
    val secrets = List(input.readSize()) {
        PassphraseSecret(input.readCiphertext() ?: throw damaged(), input.readCiphertext())
    }
    AccessData(method, wrappedKey, secrets, failedAttempts)
}

private fun DataOutputStream.writeCiphertext(ciphertext: Ciphertext?) {
    val bytes = ciphertext?.toByteArray() ?: ByteArray(0)
    writeInt(bytes.size)
    write(bytes)
}

private fun DataInputStream.readCiphertext(): Ciphertext? {
    val bytes = ByteArray(readSize()).also { readFully(it) }
    return if (bytes.isEmpty()) null else Ciphertext(bytes)
}

private fun DataInputStream.readSize(): Int = readInt().also { ensure(it in 0..MAX_SIZE) }

private fun ensure(isValid: Boolean) {
    if (!isValid) throw damaged()
}

private fun damaged() = IOException("The access data is damaged")
