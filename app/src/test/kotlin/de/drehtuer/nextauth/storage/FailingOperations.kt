package de.drehtuer.nextauth.storage

import java.io.File

/** Not an exception that the code under test could handle, like the end of the process. */
class Interruption : Error()

/** Does half of the operation with the number [step] and throws [failure] then. */
class FailingOperations(private val step: Int, private val failure: () -> Throwable) : FileOperations {
    private var count = 0
    val failed get() = count >= step

    override fun write(file: File, content: ByteArray) {
        if (isNext()) {
            file.writeBytes(content.copyOf(content.size / 2))
            throw failure()
        }
        StorageOperations.write(file, content)
    }

    override fun rename(from: File, to: File) = run { StorageOperations.rename(from, to) }

    override fun delete(file: File) = run { StorageOperations.delete(file) }

    override fun flush(directory: File) = run { StorageOperations.flush(directory) }

    private fun run(operation: () -> Unit) {
        if (isNext()) throw failure()
        operation()
    }

    private fun isNext() = ++count == step
}
