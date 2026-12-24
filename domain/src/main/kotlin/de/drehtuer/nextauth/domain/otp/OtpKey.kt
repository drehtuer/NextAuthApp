package de.drehtuer.nextauth.domain.otp

/** The secret key of an entry. It is never empty, and its text form does not contain it. */
class OtpKey(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    init {
        require(bytes.isNotEmpty()) { "The key is empty" }
    }

    fun toByteArray(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean = other is OtpKey && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "OtpKey(hidden)"
}
