package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.constants.PredefinedIcon
import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.header.KdfParameters
import app.keemobile.kotpass.database.modifiers.binaries
import app.keemobile.kotpass.database.modifiers.modifyBinaries
import app.keemobile.kotpass.database.modifiers.modifyMeta
import app.keemobile.kotpass.database.modifiers.modifyParentGroup
import app.keemobile.kotpass.models.BinaryData
import app.keemobile.kotpass.models.BinaryReference
import app.keemobile.kotpass.models.CustomIcon
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import app.keemobile.kotpass.models.Meta
import app.keemobile.kotpass.models.TimeData
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.RecycleBin
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultCodecContract
import de.drehtuer.nextauth.domain.vault.merge
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.domain.vault.withoutOpaqueData
import java.security.MessageDigest
import java.util.UUID
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import okio.Buffer
import okio.ByteString.Companion.toByteString
import org.junit.jupiter.api.Test

class KdbxVaultCodecTest : VaultCodecContract() {
    override val codec = KdbxVaultCodec()

    private val passphraseHash = PassphraseHash.of(PASSPHRASE)

    @Test
    fun `a new vault has the format of the design`() {
        val database = save(emptyVault())
        assertEquals("4.1", database.header.version.let { "${it.major}.${it.minor}" })
        assertArgon2(database, memory = 64UL * MEBIBYTE, iterations = 2U)
        assertTrue(database.content.meta.recycleBinEnabled)
        assertEquals("NextAuth", database.content.meta.generator)
    }

    @Test
    fun `an opened vault keeps its key derivation unless it is weaker than that of a new one`() {
        fun saved(memory: ULong, iterations: ULong) =
            save(openFile(encode(emptyDatabase().withArgon2(memory * MEBIBYTE, iterations))))
        assertArgon2(saved(memory = 64U, iterations = 3U), memory = 64UL * MEBIBYTE, iterations = 3U)
        assertArgon2(saved(memory = 128U, iterations = 1U), memory = 128UL * MEBIBYTE, iterations = 1U)
        assertArgon2(saved(memory = 1U, iterations = 3U), memory = 64UL * MEBIBYTE, iterations = 2U)
        assertArgon2(saved(memory = 64U, iterations = 1U), memory = 64UL * MEBIBYTE, iterations = 2U)
        // As much work as before.
        assertArgon2(saved(memory = 8U, iterations = 30U), memory = 64UL * MEBIBYTE, iterations = 4U)
        assertArgon2(save(openFile(encode(withAes(rounds = 100_000U)))), memory = 64UL * MEBIBYTE, iterations = 2U)
    }

    /** The key is not derived here, because at the limit that takes half a minute. */
    @Test
    fun `a file that can be opened is never saved so that it is too slow to open`() {
        val file = encode(emptyDatabase().withArgon2(MEBIBYTE, iterations = 1U))
        fun isTooSlow(memory: ULong, iterations: ULong) =
            KdbxHeader(file.withNumber('M', memory).withNumber('I', iterations)).isTooSlow()

        fun saved(memory: ULong, iterations: ULong): Pair<ULong, ULong> {
            val vault = KdbxReader(emptyDatabase().withArgon2(memory, iterations)).read()
            val header = assertIs<KeePassDatabase.Ver4x>(KdbxWriter(vault).write(passphraseCredentials())).header
            return assertIs<KdfParameters.Argon2>(header.kdfParameters).let { it.memory to it.iterations }
        }

        val half = MEBIBYTE / 2U
        // The memory in half MiB, and the most iterations with which the app opens the file.
        for ((halves, most) in listOf(1 to 4096, 3 to 4096, 127 to 65, 128 to 64, 129 to 64, 201 to 40, 8192 to 1)) {
            val memory = halves.toULong() * half
            assertFalse(isTooSlow(memory, most.toULong()), "$halves")
            assertTrue(isTooSlow(memory, most.toULong() + 1U), "$halves")
            val (newMemory, newIterations) = saved(memory, most.toULong())
            assertFalse(isTooSlow(newMemory, newIterations), "$halves: $newMemory, $newIterations")
        }
        assertEquals(64UL * MEBIBYTE to 64UL, saved(memory = 3U * half, iterations = 4096U))
        assertEquals(64UL * MEBIBYTE to 32UL, saved(memory = half, iterations = 4096U))
    }

    @Test
    fun `a KDBX 3 file is saved in the format of new vaults`() {
        val old = KeePassDatabase.Ver3x.create("Old", Meta(name = "Old name"), passphraseCredentials())
            .modifyParentGroup { copy(entries = testDatabase().content.group.entries) }
        val opened = assertIs<DecodeResult.Opened>(codec.decode(encode(old), passphraseHash))
        assertTrue(opened.isOldFormat)
        val vault = opened.vault
        assertEquals(listOf("Example"), vault.entries.map { it.content.provider })

        val saved = save(vault)
        val current = codec.decode(encode(saved), passphraseHash)
        assertFalse(assertIs<DecodeResult.Opened>(current).isOldFormat)
        assertArgon2(saved, memory = 64UL * MEBIBYTE, iterations = 2U)
        assertEquals("Old name", saved.content.meta.name)
    }

    @Test
    fun `only the changed field of an entry changes`() {
        val file = encode(richDatabase())
        val vault = openFile(file)
        val entry = vault.entries.single()
        val renamed = vault.copy(entries = listOf(entry.copy(content = entry.content.copy(provider = "Example Shop"))))

        val before = decode(file).content.group.entries.single()
        val after = save(renamed).content.group.entries.single()
        assertEquals("Example Shop", after.fields.title?.content)
        assertEquals(before.textsWithoutTitle(), after.textsWithoutTitle())
        assertIs<EntryValue.Encrypted>(after.fields["PIN"])
        assertEquals(before.withoutValues(), after.withoutValues())
    }

    @Test
    fun `earlier versions keep their times when an entry is edited twice`() {
        val vault = openFile(encode(richDatabase()))
        val entry = vault.entries.single()
        val versions = listOf(1L, 2L).map {
            entry.content.copy(provider = "Version $it", modified = Instant.fromEpochSeconds(1_900_000_000 + it))
        }
        val edited = entry.copy(content = versions.last(), history = listOf(entry.content, versions.first()))
        val opened = openFile(codec.encode(vault.copy(entries = listOf(edited)), passphraseHash)).entries.single()
        assertEquals(edited.history.map { it.modified }, opened.history.map { it.modified })
        assertEquals(edited.content.modified, opened.content.modified)
    }

    @Test
    fun `a merge recognises an edited vault that was saved and read again`() {
        val vault = openFile(encode(richDatabase()))
        val entry = vault.entries.single()
        val content = entry.content.copy(provider = "Edited", modified = Instant.fromEpochSeconds(1_900_000_000))
        val inMemory = vault.copy(entries = listOf(entry.copy(content = content, history = listOf(entry.content))))
        val onServer = openFile(codec.encode(inMemory, passphraseHash))
        assertEquals(onServer, merge(onServer, inMemory))
        assertEquals(onServer.withoutOpaqueData(), merge(inMemory, onServer).withoutOpaqueData())
    }

    @Test
    fun `an entry takes its attachments and its icon into another vault`() {
        val moved = openFile(encode(richDatabase())).entries.single()
        val target = emptyVault()
        val saved = save(target.copy(entries = listOf(moved.copy(folder = target.topLevel.id))))

        val entry = saved.content.group.entries.single()
        val attachments = entry.binaries.map { saved.binaries.getValue(it.hash).getContent().decodeToString() }
        assertEquals(listOf("an attachment"), attachments)
        val old = saved.binaries.getValue(entry.history.single().binaries.single().hash)
        assertEquals("an old attachment", old.getContent().decodeToString())
        assertContentEquals(ICON, saved.content.meta.customIcons.getValue(checkNotNull(entry.customIconUuid)).data)
    }

    @Test
    fun `an entry and a folder with a new ID are saved under it`() {
        val vault = openFile(encode(richDatabase()))
        val folder = vault.topLevel.copy(id = UUID.randomUUID())
        val entry = vault.entries.single().copy(id = UUID.randomUUID(), folder = folder.id)

        val saved = save(vault.copy(folders = listOf(folder), entries = listOf(entry))).content.group
        assertEquals(folder.id, saved.uuid)
        assertEquals(entry.id, saved.entries.single().uuid)
        assertEquals(entry.id, saved.entries.single().history.single().uuid)
    }

    @Test
    fun `icons that no entry uses are kept`() {
        val unused = UUID.randomUUID()
        val database = emptyDatabase().modifyMeta {
            copy(customIcons = mapOf(unused to CustomIcon(ICON, "Name", null)))
        }
        assertEquals(setOf(unused), save(openFile(encode(database))).content.meta.customIcons.keys)
    }

    @Test
    fun `a missing icon is ignored`() {
        val database = emptyDatabase().modifyParentGroup { copy(customIconUuid = UUID.randomUUID()) }
        assertEquals(emptyMap(), save(openFile(encode(database))).content.meta.customIcons)
    }

    @Test
    fun `a new recycle bin is set up like KeePass does it`() {
        val vault = emptyVault()
        val bin = testFolder("Recycle Bin", vault.topLevel.id)
        val since = Instant.fromEpochSeconds(1_800_000_100)
        val content = save(vault.copy(folders = vault.folders + bin, recycleBin = RecycleBin(bin.id, since))).content

        assertEquals(bin.id, content.meta.recycleBinUuid)
        assertEquals(since.epochSeconds, content.meta.recycleBinChanged?.epochSecond)
        assertTrue(content.meta.recycleBinEnabled)
        assertEquals(PredefinedIcon.TrashBin, content.group.groups.single().icon)
    }

    @Test
    fun `a recycle bin that does not exist is ignored`() {
        val database = emptyDatabase()
        for (id in listOf(null, UUID(0, 0), UUID.randomUUID(), database.content.group.uuid)) {
            assertNull(openFile(encode(database.modifyMeta { copy(recycleBinUuid = id) })).recycleBin)
        }
    }

    @Test
    fun `other tags stay next to the favourite mark`() {
        val entry = Entry(UUID.randomUUID(), tags = listOf("one", "Favorite", "two"))
        val vault = openFile(encode(emptyDatabase().modifyParentGroup { copy(entries = listOf(entry)) }))
        assertTrue(vault.entries.single().content.favourite)
        assertEquals(listOf("one", "Favorite", "two"), savedTags(vault, favourite = true))
        assertEquals(listOf("one", "two"), savedTags(vault, favourite = false))
    }

    @Test
    fun `missing times and fields get a default`() {
        val noTimes = TimeData(null, null, null, null, null)
        val entry = Entry(UUID.randomUUID(), times = noTimes, fields = EntryFields.of())
        val empty = assertIs<KeePassDatabase.Ver4x>(emptyDatabase())
        // Not with modifyParentGroup, which sets the times.
        val group = empty.content.group.copy(times = noTimes, entries = listOf(entry))
        val database = empty.copy(content = empty.content.copy(group = group))
        val opened = openFile(encode(database))
        assertEquals("", opened.entries.single().content.provider)
        assertEquals(Instant.fromEpochSeconds(0), opened.entries.single().created)
        assertEquals(Instant.fromEpochSeconds(0), opened.topLevel.moved)
    }

    @Test
    fun `the text forms of opaque data contain nothing from the vault`() {
        val vault = openFile(encode(richDatabase()))
        val texts = listOf(vault.opaque, vault.topLevel.opaque, vault.entries.single().content.opaque).map { "$it" }
        assertEquals(listOf("DatabaseData(hidden)", "FolderData(hidden)", "EntryData(hidden)"), texts)
    }

    /** The file does not say that it needs a key file, so the app cannot tell this from a wrong passphrase. */
    @Test
    fun `a file that needs a key file is not opened`() {
        val credentials = Credentials.from(EncryptedValue.fromString(PASSPHRASE), "a key file".encodeToByteArray())
        val database = KeePassDatabase.Ver4x.create("NextAuth", Meta(), credentials)
        assertFails(DecodeProblem.WRONG_PASSPHRASE, encode(database), passphraseHash)
    }

    @Test
    fun `a wrong passphrase of a KDBX 3 file is recognised`() {
        val file = encode(KeePassDatabase.Ver3x.create("Old", Meta(), passphraseCredentials()))
        // Without a checksum of the key, the result of decrypting is random, so that several have to be tried.
        for (number in 1..200) {
            assertFails(DecodeProblem.WRONG_PASSPHRASE, file, PassphraseHash.of("wrong $number"))
        }
    }

    @Test
    fun `files of other KeePass versions are recognised`() {
        val file = encode(emptyDatabase())
        val keePass1 = file.copyOf().also { it[4] = 0x65 }
        val version5 = file.copyOf().also { it[10] = 5 }
        val version2 = file.copyOf().also { it[10] = 2 }
        for (other in listOf(keePass1, version5, version2)) assertFails(DecodeProblem.UNKNOWN_FORMAT, other)
    }

    @Test
    fun `every damaged byte is noticed`() {
        val file = encode(richDatabase().withArgon2(memory = MEBIBYTE, iterations = 1U))
        val positions = (12 until file.size).filter { it < 300 || it % 97 == 0 }
        for (position in positions) {
            val damaged = file.copyOf().also { it[position] = (it[position] + 1).toByte() }
            val result = codec.decode(damaged, passphraseHash)
            assertIs<DecodeResult.Failed>(result, "byte $position")
        }
    }

    @Test
    fun `a file with the same ID twice is damaged`() {
        val entry = testDatabase().content.group.entries.first()
        val database = emptyDatabase().modifyParentGroup { copy(entries = listOf(entry, entry)) }
        assertFails(DecodeProblem.DAMAGED, encode(database), passphraseHash)
    }

    @Test
    fun `a file that needs too much memory is recognised`() {
        val file = encode(emptyDatabase().withArgon2(memory = MEBIBYTE, iterations = 1U))
        val memory = Runtime.getRuntime().maxMemory().toULong() * 2U
        assertFails(DecodeProblem.TOO_MUCH_MEMORY, file.withMemory(memory), passphraseHash)
    }

    @Test
    fun `a file whose key would take too long to derive is refused before that`() {
        val file = encode(emptyDatabase().withArgon2(memory = MEBIBYTE, iterations = 1U))
        for (iterations in listOf(4097U, UInt.MAX_VALUE).map { it.toULong() } + ULong.MAX_VALUE) {
            assertFails(DecodeProblem.TOO_SLOW, file.withNumber('I', iterations), passphraseHash)
        }
        // Without any memory, the number of iterations alone counts.
        assertFails(DecodeProblem.TOO_SLOW, file.withNumber('M', 0U).withNumber('I', 1UL shl 32), passphraseHash)
        assertFails(DecodeProblem.TOO_SLOW, encode(withAes(rounds = 200_000_001U)), passphraseHash)
        assertFails(DecodeProblem.TOO_SLOW, encode(oldDatabase()).withOldRounds(200_000_001U), passphraseHash)
        assertFails(DecodeProblem.TOO_SLOW, encode(oldDatabase()).withOldRounds(ULong.MAX_VALUE), passphraseHash)
    }

    @Test
    fun `files with other settings of the key open`() {
        for (database in listOf(withAes(rounds = 100_000U), oldDatabase())) openFile(encode(database))
    }

    private fun oldDatabase() = KeePassDatabase.Ver3x.create("Old", Meta(), passphraseCredentials())

    private fun withAes(rounds: ULong): KeePassDatabase {
        val database = assertIs<KeePassDatabase.Ver4x>(emptyDatabase())
        val salt = assertIs<KdfParameters.Argon2>(database.header.kdfParameters).salt
        return database.copy(header = database.header.copy(kdfParameters = KdfParameters.Aes(rounds, salt)))
    }

    /** Replaces the rounds in the header of a KDBX 3 file, which has no checksum. */
    private fun ByteArray.withOldRounds(rounds: ULong): ByteArray {
        val value = Buffer().write(this).indexOf(byteArrayOf(6, 8, 0).toByteString()).toInt() + 3
        return copyOf().also { for (index in 0 until 8) it[value + index] = (rounds shr (8 * index)).toByte() }
    }

    private fun ByteArray.withMemory(memory: ULong) = withNumber('M', memory)

    /** Replaces a number in the header and corrects the checksum behind it, as everyone can without the passphrase. */
    private fun ByteArray.withNumber(name: Char, number: ULong): ByteArray {
        val buffer = Buffer().write(this)
        val value = buffer.indexOf(byteArrayOf(name.code.toByte(), 8, 0, 0, 0).toByteString()).toInt() + 5
        val headerSize = buffer.indexOf(byteArrayOf(0, 4, 0, 0, 0, 13, 10, 13, 10).toByteString()).toInt() + 9
        val changed = copyOf()
        for (index in 0 until 8) changed[value + index] = (number shr (8 * index)).toByte()
        MessageDigest.getInstance("SHA-256").digest(changed.copyOf(headerSize)).copyInto(changed, headerSize)
        return changed
    }

    private fun Entry.textsWithoutTitle() = fields.map { (name, value) -> name to value.content }.toMap() - "Title"

    /** Without what contains protected values, which kotpass compares with their random salt. */
    private fun Entry.withoutValues() = copy(fields = EntryFields.of(), history = emptyList())

    private fun savedTags(vault: Vault, favourite: Boolean): List<String> {
        val entry = vault.entries.single()
        val changed = entry.copy(content = entry.content.copy(favourite = favourite))
        return save(vault.copy(entries = listOf(changed))).content.group.entries.single().tags
    }

    private fun emptyVault() = Vault.empty(UUID.randomUUID(), TEST_TIME)

    private fun openFile(file: ByteArray): Vault =
        assertIs<DecodeResult.Opened>(codec.decode(file, passphraseHash)).vault

    private fun save(vault: Vault) = assertIs<KeePassDatabase.Ver4x>(decode(codec.encode(vault, passphraseHash)))

    private fun assertArgon2(database: KeePassDatabase.Ver4x, memory: ULong, iterations: ULong) {
        val parameters = assertIs<KdfParameters.Argon2>(database.header.kdfParameters)
        assertEquals(KdfParameters.Argon2.Variant.Argon2id, parameters.variant)
        assertEquals(
            listOf(memory, iterations, 2UL),
            parameters.run {
                listOf(memory, iterations, parallelism.toULong())
            },
        )
    }

    private fun KeePassDatabase.withArgon2(memory: ULong, iterations: ULong): KeePassDatabase {
        val database = assertIs<KeePassDatabase.Ver4x>(this)
        val parameters = assertIs<KdfParameters.Argon2>(database.header.kdfParameters)
        return database.copy(
            header = database.header.copy(kdfParameters = parameters.copy(memory = memory, iterations = iterations)),
        )
    }

    /** One entry with data that the app does not show. */
    private fun richDatabase(): KeePassDatabase {
        val attachment = BinaryData.Uncompressed(false, "an attachment".encodeToByteArray())
        val old = BinaryData.Uncompressed(true, "an old attachment".encodeToByteArray())
        val icon = UUID.randomUUID()
        val example = testDatabase().content.group.entries.first()
        val entry = example.copy(
            customIconUuid = icon,
            foregroundColor = "#FF0000",
            fields = example.fields + ("PIN" to secret("1234")) + ("Password" to secret("a made-up password")),
            binaries = listOf(BinaryReference(attachment.hash, "file.txt")),
            history = listOf(example.copy(binaries = listOf(BinaryReference(old.hash, "old.txt")))),
        )
        return emptyDatabase()
            .modifyParentGroup { copy(entries = listOf(entry)) }
            .modifyMeta { copy(customIcons = mapOf(icon to CustomIcon(ICON, "Name", null))) }
            .modifyBinaries { mapOf(attachment.hash to attachment, old.hash to old) }
    }

    private fun secret(text: String) = EntryValue.Encrypted(EncryptedValue.fromString(text))

    private companion object {
        val ICON = byteArrayOf(1, 2, 3)
        const val MEBIBYTE = 1024UL * 1024UL
    }
}
