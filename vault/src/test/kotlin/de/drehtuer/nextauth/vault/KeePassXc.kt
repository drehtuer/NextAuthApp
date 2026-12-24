package de.drehtuer.nextauth.vault

import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue

/** Runs `keepassxc-cli` on the file [database], which opens with [passphrase]. */
class KeePassXc(private val database: File, private val passphrase: String) {
    /**
     * Creates [database] with the content of the test resource [name], which is in KeePass's XML format.
     *
     * `keepassxc-cli` creates files with AES-KDF, and as KDBX 3.1 if they contain nothing that needs KDBX 4. It keeps
     * the format of an existing file, though. Therefore it merges the content into an empty vault in the format of the
     * app, and writes that file.
     */
    fun importResource(name: String, directory: File) {
        val imported = directory.resolve("imported.kdbx")
        KeePassXc(imported, passphrase).importAsNewFile(name, directory)
        database.writeBytes(encode(emptyDatabase()))
        run("merge", "-q", "-s", database.path, imported.path)
    }

    /** Like [importResource], but leaves the format to KeePassXC and keeps the settings, which a merge drops. */
    fun importAsNewFile(name: String, directory: File) {
        val xml = directory.resolve("import.xml")
        xml.writeBytes(checkNotNull(javaClass.getResourceAsStream(name)).readBytes())
        run("import", "-q", "-p", "-t", "100", xml.path, database.path, input = "$passphrase\n$passphrase\n")
    }

    /** The paths of all groups (ending with `/`) and entries. */
    fun paths(): Set<String> = run("ls", "-q", "-R", "-f", database.path).lines().filter { it.isNotEmpty() }.toSet()

    /** The value of the field [name] of the entry at [path], also if it is protected. */
    fun field(path: String, name: String): String =
        run("show", "-q", "-s", "-a", name, database.path, path).removeSuffix("\n")

    /** The current time-based code of the entry at [path]. */
    fun code(path: String): String = run("show", "-q", "-t", database.path, path).trim()

    /** The whole content, in KeePass's XML format. */
    fun export(): String = run("export", "-q", database.path)

    /** Runs a command that asks for the passphrase and returns what it prints. */
    fun run(vararg arguments: String, input: String = "$passphrase\n"): String {
        val process = ProcessBuilder("keepassxc-cli", *arguments).redirectErrorStream(true).start()
        process.outputStream.use { it.write(input.toByteArray()) }
        val output = process.inputStream.readAllBytes().decodeToString()
        assertTrue(process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS), "keepassxc-cli did not end")
        assertTrue(process.exitValue() == 0, "keepassxc-cli ${arguments.first()} failed: $output")
        return output
    }

    private companion object {
        const val TIMEOUT_SECONDS = 30L
    }
}
