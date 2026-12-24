package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.vault.StoreResult
import java.io.File
import java.io.IOException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateVaultFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val directory get() = folder.root
    private val files by lazy { PrivateVaultFiles(directory) }

    private val first = "first".encodeToByteArray()
    private val second = "second version".encodeToByteArray()
    private val third = "the third version".encodeToByteArray()

    @Test
    fun `without a vault there is nothing to read`() {
        assertFalse(files.exists())
        assertNull(files.read())
        assertNull(files.readPrevious())
    }

    @Test
    fun `the vault is stored and the version before is kept`() {
        assertEquals(StoreResult.STORED, files.replace(first))
        assertTrue(files.exists())
        assertContentEquals(first, files.read())
        assertNull(files.readPrevious())

        files.replace(second)
        files.replace(third)
        assertContentEquals(third, files.read())
        assertContentEquals(second, files.readPrevious())
        assertOnlyVaultFiles()
    }

    @Test
    fun `the previous copy can be deleted alone`() {
        files.replace(first)
        files.replace(second)
        assertTrue(files.deletePrevious())
        assertNull(files.readPrevious())
        assertContentEquals(second, files.read())
    }

    @Test
    fun `deleting leaves nothing, also of an interrupted save`() {
        files.replace(first)
        files.replace(second)
        directory.resolve("auth.kdbx.new").writeText("rest")
        assertTrue(files.delete())
        assertFalse(files.exists())
        assertEquals(emptyList(), directory.list()?.toList())
        assertTrue(files.delete())
    }

    @Test
    fun `the previous copy counts as a vault`() {
        directory.resolve("auth.kdbx.previous").writeBytes(first)
        assertTrue(files.exists())
        assertNull(files.read())
        assertContentEquals(first, files.readPrevious())
    }

    @Test
    fun `the previous copy replaces a damaged vault and is kept, also when the app ends at any step`() {
        interruptEveryStep { directory, operations ->
            directory.resolve("auth.kdbx").writeText("damaged")
            PrivateVaultFiles(directory, operations).restorePrevious()
        }.forEach { files ->
            assertContentEquals(first, files.readPrevious())
            assertEquals(StoreResult.STORED, files.restorePrevious())
            assertContentEquals(first, files.read())
            assertContentEquals(first, files.readPrevious())
        }
    }

    @Test
    fun `without a previous copy, nothing is restored`() {
        files.replace(first)
        assertEquals(StoreResult.FAILED, files.restorePrevious())
        assertContentEquals(first, files.read())
    }

    @Test
    fun `when the app ends at any step, a complete vault remains and the next save works`() {
        val steps = interruptEveryStep { directory, operations ->
            PrivateVaultFiles(directory, operations).replace(third)
        }
            .onEach { files ->
                val content = checkNotNull(files.read()).decodeToString()
                assertTrue(content == second.decodeToString() || content == third.decodeToString(), content)
                val previous = checkNotNull(files.readPrevious()).decodeToString()
                assertTrue(previous == first.decodeToString() || previous == second.decodeToString(), previous)

                assertEquals(StoreResult.STORED, files.replace(third))
                assertContentEquals(third, files.read())
            }
        assertTrue(steps.size >= 4, "${steps.size} steps")
    }

    @Test
    fun `when the app ends while deleting, the vault is there or everything is gone`() {
        interruptEveryStep { directory, operations -> PrivateVaultFiles(directory, operations).delete() }
            .forEach { files -> if (files.exists()) assertContentEquals(second, files.read()) }
    }

    @Test
    fun `when a step fails, the vault stays as it was`() {
        var step = 0
        do {
            step++
            val directory = folder.newFolder()
            val files = filledFiles(directory)
            val operations = FailingOperations(step) { IOException("write failed: EIO (I/O error)") }
            val result = PrivateVaultFiles(directory, operations).replace(third)

            // After the last rename the new version is the vault, even if flushing the directory failed.
            val expected = if (result == StoreResult.STORED) third else second
            assertContentEquals(expected, files.read(), "step $step")
            assertFalse(directory.resolve("auth.kdbx.new").exists(), "step $step")
        } while (operations.failed)
    }

    @Test
    fun `a failed deletion is reported`() {
        filledFiles(directory)
        val files = PrivateVaultFiles(directory, FailingOperations(1) { IOException() })
        assertFalse(files.deletePrevious())
        assertTrue(files.deletePrevious())
    }

    @Test
    fun `a full storage is recognised`() {
        filledFiles(directory)
        for (message in listOf("write failed: ENOSPC (No space left on device)", "No space left on device")) {
            val operations = FailingOperations(1) { IOException(message) }
            assertEquals(StoreResult.STORAGE_FULL, PrivateVaultFiles(directory, operations).replace(third))
        }
        val operations = FailingOperations(1) { IOException() }
        assertEquals(StoreResult.FAILED, PrivateVaultFiles(directory, operations).replace(third))
        assertContentEquals(second, files.read())
    }

    /** Runs [action] on a directory with two versions, once for each step, and ends it there. */
    private fun interruptEveryStep(action: (File, FileOperations) -> Unit): List<PrivateVaultFiles> = buildList {
        while (true) {
            val directory = folder.newFolder()
            filledFiles(directory)
            val operations = FailingOperations(step = size + 1) { Interruption() }
            val interrupted = runCatching { action(directory, operations) }.exceptionOrNull()
            if (interrupted == null) break
            assertFailsWith<Interruption> { throw interrupted }
            add(PrivateVaultFiles(directory))
        }
    }

    private fun filledFiles(directory: File) = PrivateVaultFiles(directory).apply {
        replace(first)
        replace(second)
    }

    private fun assertOnlyVaultFiles() =
        assertEquals(setOf("auth.kdbx", "auth.kdbx.previous"), directory.list()?.toSet())

    /** Not an exception that the code under test could handle, like the end of the process. */
    private class Interruption : Error()

    /** Does half of the operation with the number [step] and throws [failure] then. */
    private class FailingOperations(private val step: Int, private val failure: () -> Throwable) : FileOperations {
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
}
