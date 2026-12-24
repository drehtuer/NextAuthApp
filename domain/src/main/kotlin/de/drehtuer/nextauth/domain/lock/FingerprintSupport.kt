package de.drehtuer.nextauth.domain.lock

/** Whether the fingerprint can be chosen for quick unlock, and otherwise why not. */
enum class FingerprintSupport {
    AVAILABLE,

    /** The user has not added a fingerprint in the phone's settings. */
    NOT_ENROLLED,

    /** The phone has no sensor that is secure enough, or it cannot be used now. */
    NO_SENSOR,
}
