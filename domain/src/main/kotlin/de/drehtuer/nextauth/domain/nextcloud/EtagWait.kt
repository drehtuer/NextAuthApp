package de.drehtuer.nextauth.domain.nextcloud

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Tells how long to wait before a version on the server is replaced (design.md, D6). Nextcloud can give two versions
 * that were uploaded in the same second the same ETag. If every version is replaced in a later second than the one it
 * was uploaded in, this cannot happen.
 */
class EtagWait(private val time: TimeSource) {
    private var etag: String? = null
    private var settled: TimeMark = time.markNow()

    /** To be called for every answer of the server that names its version, with the [age] if it is known. */
    fun seen(etag: String, age: Duration?) {
        val isOld = age != null && age >= RESOLUTION
        if (isOld || etag != this.etag) {
            settled = time.markNow() + if (isOld) Duration.ZERO else RESOLUTION
            this.etag = etag
        }
    }

    /** The time until the version with this [etag] can be replaced. */
    fun remaining(etag: String): Duration =
        if (etag == this.etag) (-settled.elapsedNow()).coerceAtLeast(Duration.ZERO) else RESOLUTION

    private companion object {
        /** Nextcloud's ETag contains the time in whole seconds. */
        val RESOLUTION = 1.seconds
    }
}
