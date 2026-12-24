package de.drehtuer.nextauth.domain.otp

/** Base32 by RFC 4648, the text form of keys. */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val BITS_PER_CHARACTER = 5
    private const val LOW_FIVE_BITS = 0x1f

    /**
     * The bytes of [text], or null if it is empty or not valid. Spaces, lower case and missing padding are accepted,
     * because providers show keys like this.
     */
    fun decode(text: String): ByteArray? {
        val characters = text.filterNot { it.isWhitespace() }.trimEnd('=')
        val values = characters.map { ALPHABET.indexOf(if (it in 'a'..'z') it.uppercaseChar() else it) }
        val surplusBits = values.size * BITS_PER_CHARACTER % Byte.SIZE_BITS
        // With five or more surplus bits, the last character would be superfluous, so something is missing.
        if (values.isEmpty() || -1 in values || surplusBits >= BITS_PER_CHARACTER) return null

        return regroup(values, BITS_PER_CHARACTER, Byte.SIZE_BITS).map(Int::toByte).toByteArray()
    }

    /** The text form of [bytes], without padding. */
    fun encode(bytes: ByteArray): String {
        val values = bytes.map { it.toUByte().toInt() }
        val surplusBits = values.size * Byte.SIZE_BITS % BITS_PER_CHARACTER
        val complete = regroup(values, Byte.SIZE_BITS, BITS_PER_CHARACTER)
        val last = if (surplusBits == 0) emptyList() else listOf(values.last() shl (BITS_PER_CHARACTER - surplusBits))
        return (complete + last).joinToString("") { ALPHABET[it and LOW_FIVE_BITS].toString() }
    }

    /** Reads [values] of [from] bits each as one sequence of bits, and splits it into values of [to] bits each. */
    private fun regroup(values: List<Int>, from: Int, to: Int): List<Int> = buildList {
        var buffer = 0
        var bits = 0
        for (value in values) {
            buffer = (buffer shl from) or value
            bits += from
            while (bits >= to) {
                bits -= to
                add(buffer shr bits)
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
    }
}
