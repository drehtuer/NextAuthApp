package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.KeePassDatabase
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.w3c.dom.Element

/** Which data of a KeePassXC file is lost when kotpass reads and saves it (design.md, D3). */
@Tag("keepassxc")
class LostDataTest {
    @TempDir
    lateinit var directory: File

    /** If this fails after an update of kotpass, correct the list here and in design.md, D3. */
    @Test
    fun `kotpass loses only outer spaces and auto-type associations without a sequence`() = assertLittleIsLost {
        encode(assertIs<KeePassDatabase.Ver4x>(decode(it)))
    }

    @Test
    fun `the app loses no more than kotpass`() = assertLittleIsLost {
        val codec = KdbxVaultCodec()
        val hash = PassphraseHash.of(PASSPHRASE)
        codec.encode(assertIs<DecodeResult.Opened>(codec.decode(it, hash)).vault, hash)
    }

    private fun assertLittleIsLost(save: (ByteArray) -> ByteArray) {
        val file = directory.resolve("auth.kdbx")
        val keePassXc = KeePassXc(file, PASSPHRASE)
        keePassXc.createRichFile(file)
        val before = flatten(keePassXc.export())
        assertContainsEverything(before)

        file.writeBytes(save(file.readBytes()))

        val after = flatten(keePassXc.export())
        val lost = (before.keys + after.keys).filter { before[it] != after[it] }
        assertEquals(
            setOf(
                "String[Notes]/Value1",
                "String[Spaces]/Value1",
                "AutoType1/Association2",
                "AutoType1/Association2/Window1",
                "AutoType1/Association2/KeystrokeSequence1",
            ),
            // The same for the entry and the versions in its history.
            lost.map { it.replace(Regex(".*/Entry[0-9]+/"), "") }.toSet(),
        )
        val notes = lost.filter { it.endsWith("String[Notes]/Value1") }
        assertEquals(notes.map { before[it]?.trim() }, notes.map { after[it] })
    }

    /** So that the comparison does not pass because KeePassXC left something out. */
    private fun assertContainsEverything(content: Map<String, String>) {
        val paths = content.keys
        assertEquals(DELETED_OBJECTS, paths.count { it.matches(Regex(".*/DeletedObject[0-9]+")) })
        assertEquals(1, paths.count { it.endsWith("Group1/Group2/Entry1") }, "recycle bin")
        assertEquals(HISTORY, paths.count { it.matches(Regex("/Root1/Group1/Entry1/History1/Entry[0-9]+")) })
        assertEquals(2, paths.count { it.matches(Regex("/Root1/Group1/Entry1/Binary\\[[^/]*]")) })
        assertEquals(
            "protected custom value",
            content["/Root1/Group1/Entry1/String[Custom secret]/Value1"]?.substringAfter(' '),
        )
        for (key in listOf("/Meta1/CustomData1/Item[meta-data]", "/Root1/Group1/Group1/CustomData1/Item[group-data]")) {
            assertContains(paths, key)
        }
    }

    private fun KeePassXc.createRichFile(file: File) {
        importAsNewFile("/keepassxc-rich.xml", directory)
        val attachment = directory.resolve("attachment.bin").apply {
            writeBytes(ByteArray(ATTACHMENT_SIZE) { it.toByte() })
        }
        val empty = directory.resolve("empty.txt").apply { writeText("") }
        run("attachment-import", "-q", file.path, "Rich", "binary äö.bin", attachment.path)
        run("attachment-import", "-q", file.path, "Rich", "empty.txt", empty.path)
        run("attachment-import", "-q", file.path, "To recycle", "the same.bin", attachment.path)
        run("edit", "-q", "-u", "edited", file.path, "Rich")
        run("rm", "-q", file.path, "To recycle")
        run("rm", "-q", file.path, "To delete")
        run("rm", "-q", file.path, "Recycle Bin/To delete")
    }

    /**
     * The texts and attributes of all elements by their path. Elements of the same name are told apart by their key, or
     * numbered if they have none. The time that KeePassXC adds to custom data with each save is left out.
     */
    private fun flatten(xml: String): Map<String, String> = buildMap {
        fun visit(element: Element, path: String) {
            val attributes = (0 until element.attributes.length).map { element.attributes.item(it).toString() }.sorted()
            val children = (0 until element.childNodes.length).map(element.childNodes::item).filterIsInstance<Element>()
            put(path, (attributes + if (children.isEmpty()) element.textContent else "").joinToString(" "))
            val numbers = mutableMapOf<String, Int>()
            for (child in children) {
                val number = numbers.merge(child.tagName, 1, Int::plus)
                val key = child.getElementsByTagName("Key").item(0)?.takeIf { it.parentNode === child }?.textContent
                if (key != "_LAST_MODIFIED") visit(child, "$path/${child.tagName}${key?.let { "[$it]" } ?: number}")
            }
        }
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        visit(document.documentElement, "")
    }

    private companion object {
        const val ATTACHMENT_SIZE = 5000

        /** One from the file and one from deleting an entry permanently. */
        const val DELETED_OBJECTS = 2

        /** Two from the file, and one for each change: two attachments and an edit. */
        const val HISTORY = 5
    }
}
