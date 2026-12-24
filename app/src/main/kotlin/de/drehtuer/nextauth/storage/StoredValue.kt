package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/**
 * A value in the file [name] of [directory], the app's private storage. The first byte is the version of the format.
 *
 * @param writeValue has to write what [readValue] expects
 * @param readValue throws an [IOException] if the content is damaged
 */
internal class StoredValue<T : Any>(
    private val directory: File,
    name: String,
    private val operations: FileOperations,
    private val writeValue: DataOutputStream.(T) -> Unit,
    private val readValue: DataInputStream.() -> T,
) {
    private val file = directory.resolve(name)
    private val temporary = directory.resolve("$name.new")

    /** The value, or null if there is none or it cannot be read. */
    fun load(): T? = try {
        DataInputStream(ByteArrayInputStream(file.readBytes())).use {
            ensure(it.readByte().toInt() == FORMAT)
            it.readValue()
        }
    } catch (_: IOException) {
        null
    }

    /** False if this failed. The value is the one from before then. */
    fun save(value: T): Boolean = succeeds {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeByte(FORMAT)
            it.writeValue(value)
        }
        operations.replace(file, temporary, bytes.toByteArray())
        operations.flush(directory)
    }

    fun delete(): Boolean = succeeds {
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

    private companion object {
        const val FORMAT = 1
    }
}

/** Far more than anything stored needs. Keeps damaged data from filling the memory. */
private const val MAX_SIZE = 1024

internal fun DataOutputStream.writeCiphertext(ciphertext: Ciphertext?) {
    val bytes = ciphertext?.toByteArray() ?: ByteArray(0)
    writeInt(bytes.size)
    write(bytes)
}

internal fun DataInputStream.readCiphertext(): Ciphertext? {
    val bytes = ByteArray(readSize()).also { readFully(it) }
    return if (bytes.isEmpty()) null else Ciphertext(bytes)
}

internal fun DataInputStream.readSize(): Int = readInt().also { ensure(it in 0..MAX_SIZE) }

internal fun ensure(isValid: Boolean) {
    if (!isValid) throw damaged()
}

internal fun damaged() = IOException("The stored data is damaged")
