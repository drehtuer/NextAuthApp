package de.drehtuer.nextauth.domain.vault

/** What the user can change of an entry. The key and the settings of the code stay. The text form contains nothing. */
data class EntryTexts(val provider: String, val account: String, val link: String, val note: String) {
    constructor(content: EntryContent) : this(content.provider, content.account, content.link, content.note)

    /** The problems of these texts for an entry that had [before]. A link of another app can stay as it is. */
    fun problems(before: EntryTexts): Set<EntryProblem> = buildSet {
        if (provider.isBlank() && account.isBlank()) add(EntryProblem.NO_NAME)
        if (link != before.link && link.isNotBlank() && !isWebAddress(link.trim())) add(EntryProblem.INVALID_LINK)
    }

    internal fun trimmed() = EntryTexts(provider.trim(), account.trim(), link.trim(), note)

    override fun toString(): String = "EntryTexts(hidden)"
}
