package de.drehtuer.nextauth.domain.settings

/** Keeps the settings in memory. While [fails] is set, nothing can be saved or deleted. */
class FakeSettingsStore(var settings: Settings? = null) : SettingsStore {
    var fails = false

    override fun load() = settings

    override fun save(settings: Settings): Boolean {
        if (!fails) this.settings = settings
        return !fails
    }

    override fun delete(): Boolean {
        if (!fails) settings = null
        return !fails
    }
}
