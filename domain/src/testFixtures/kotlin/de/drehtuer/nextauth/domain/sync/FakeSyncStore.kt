package de.drehtuer.nextauth.domain.sync

/** Keeps the data in memory. While [fails] is set, nothing can be saved or deleted. */
class FakeSyncStore(var data: SyncData? = null) : SyncStore {
    var fails = false

    override fun load() = data

    override fun save(data: SyncData): Boolean {
        if (!fails) this.data = data
        return !fails
    }

    override fun delete(): Boolean {
        if (!fails) data = null
        return !fails
    }
}
