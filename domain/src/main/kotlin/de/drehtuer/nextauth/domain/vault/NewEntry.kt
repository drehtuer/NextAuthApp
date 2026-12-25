package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpKey
import java.util.UUID
import kotlin.time.Instant

/** An entry that is not in the vault yet. The text form contains nothing of it. */
data class NewEntry(val account: OtpAccount, val link: String = "") {
    override fun toString(): String = "NewEntry(hidden)"
}

/** The entries with this [key]. Those in the recycle bin do not count, because the user does not see them. */
fun Vault.entriesWithKey(key: OtpKey): List<VaultEntry> = listedEntries().filter { it.content.parameters?.key == key }

/** Adds [entry] with the [id] to [folder], or to the top level if there is no such folder any more. */
fun Vault.withEntry(entry: NewEntry, id: UUID, folder: UUID, now: Instant): Vault {
    val time = now.inWholeSeconds()
    val content = EntryContent(
        provider = entry.account.provider,
        account = entry.account.name,
        link = entry.link,
        parameters = entry.account.parameters,
        modified = time,
    )
    val place = folder.takeIf { id -> folders.any { it.id == id } } ?: topLevel.id
    return copy(entries = entries + VaultEntry(id, place, content, created = time, moved = time))
}

/** Adds all [entries] to [folder], or to the top level if there is no such folder any more. */
fun Vault.withEntries(entries: List<NewEntry>, folder: UUID, now: Instant): Vault =
    entries.fold(this) { vault, entry -> vault.withEntry(entry, UUID.randomUUID(), folder, now) }

/** A folder that an entry can be put into. The [path] has the names of the folders around it and its own. */
data class FolderChoice(val id: UUID, val path: List<String>) {
    override fun toString(): String = "FolderChoice($id)"
}

/** All folders apart from the top level and the recycle bin, in the order of their paths. */
fun Vault.folderChoices(): List<FolderChoice> {
    val tree = FolderTree(folders, recycleBin?.folder)
    fun path(folder: VaultFolder): List<VaultFolder> =
        generateSequence(folder) { child -> child.parent?.let(tree::get) }.toList().dropLast(1).reversed()
    return folders.filter { it.parent != null && tree.recycledSince(it.id) == null }
        .map { folder -> FolderChoice(folder.id, path(folder).map { it.name }) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path.joinToString("\n") })
}
