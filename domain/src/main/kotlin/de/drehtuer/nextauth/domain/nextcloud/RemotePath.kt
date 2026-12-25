package de.drehtuer.nextauth.domain.nextcloud

/** The place of the vault in the user's files on the server. */
data class RemotePath(val folders: List<String>, val file: String) {
    /** The path as the user enters it. */
    override fun toString(): String = (folders + file).joinToString("/")

    companion object {
        val DEFAULT = RemotePath(listOf("NextAuth"), "auth.kdbx")

        /** The path in [input], or null if it does not name a KeePass file. */
        fun parse(input: String): RemotePath? {
            val parts = input.trim().removePrefix("/").split('/')
            val isPath = parts.none { it.isBlank() || it == "." || it == ".." }
            val isKeePass = parts.last().endsWith(".kdbx", ignoreCase = true)
            return if (isPath && isKeePass) RemotePath(parts.dropLast(1), parts.last()) else null
        }
    }
}
