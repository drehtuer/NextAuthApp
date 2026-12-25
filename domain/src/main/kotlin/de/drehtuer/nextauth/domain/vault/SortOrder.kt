package de.drehtuer.nextauth.domain.vault

/** What entries are sorted by. */
enum class EntryOrder { PROVIDER, ACCOUNT, ADDED }

/** What folders are sorted by. */
enum class FolderOrder { NAME, CREATED }

/** The order that the user has chosen. It applies to all folders and belongs to the phone, not to the vault. */
data class SortOrder(
    val entries: EntryOrder = EntryOrder.PROVIDER,
    val areEntriesDescending: Boolean = false,
    val folders: FolderOrder = FolderOrder.NAME,
    val areFoldersDescending: Boolean = false,
)

private val BY_PROVIDER = compareBy<VaultEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.content.provider }
private val BY_ACCOUNT = compareBy<VaultEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.content.account }

/** By provider and account. The ID makes the order of equal entries the same each time. */
internal val DEFAULT_ENTRY_ORDER: Comparator<VaultEntry> = BY_PROVIDER.then(BY_ACCOUNT).thenBy { it.id }

internal val SortOrder.entryComparator: Comparator<VaultEntry>
    get() = when (entries) {
        EntryOrder.PROVIDER -> DEFAULT_ENTRY_ORDER
        EntryOrder.ACCOUNT -> BY_ACCOUNT.then(DEFAULT_ENTRY_ORDER)
        EntryOrder.ADDED -> compareBy<VaultEntry> { it.created }.then(DEFAULT_ENTRY_ORDER)
    }.let { if (areEntriesDescending) it.reversed() else it }

internal val SortOrder.folderComparator: Comparator<VaultFolder>
    get() {
        val byName = compareBy<VaultFolder, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id }
        val comparator = when (folders) {
            FolderOrder.NAME -> byName
            FolderOrder.CREATED -> compareBy<VaultFolder> { it.created }.then(byName)
        }
        return if (areFoldersDescending) comparator.reversed() else comparator
    }
