package de.drehtuer.nextauth.storage

import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** The steps that change files, so that tests can interrupt each of them. All can throw an `IOException`. */
interface FileOperations {
    /** Writes [content] and waits until it is on the disk. */
    fun write(file: File, content: ByteArray)

    /** Renames [from] to [to] and replaces what is there, as one step that happens completely or not at all. */
    fun rename(from: File, to: File)

    /** Deletes [file] if it exists. */
    fun delete(file: File)

    /** Waits until the changed names in [directory] are on the disk. */
    fun flush(directory: File)
}

/** Replaces [file] with [content] as one step, by writing to [temporary] first. */
fun FileOperations.replace(file: File, temporary: File, content: ByteArray) {
    write(temporary, content)
    rename(temporary, file)
}

object StorageOperations : FileOperations {
    override fun write(file: File, content: ByteArray) = FileOutputStream(file).use {
        it.write(content)
        it.fd.sync()
    }

    override fun rename(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    override fun delete(file: File) {
        Files.deleteIfExists(file.toPath())
    }

    override fun flush(directory: File) =
        FileChannel.open(directory.toPath(), StandardOpenOption.READ).use { it.force(true) }
}
