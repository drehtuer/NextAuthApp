package de.drehtuer.nextauth.domain.vault

/** The entries that are not in the recycle bin, by provider and account. */
fun Vault.listedEntries(): List<VaultEntry> {
    val tree = FolderTree(folders, recycleBin?.folder)
    return entries.filter { tree.recycledSince(it.folder) == null }
        .sortedWith(
            compareBy<VaultEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.content.provider }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.content.account }
                .thenBy { it.id },
        )
}
