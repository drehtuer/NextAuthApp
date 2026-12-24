package de.drehtuer.nextauth.domain.google

/** The content is not what it should be. The message says nothing about it, because it can contain keys. */
internal class DamagedExportException : Exception("The export is damaged")

/** One value of a message in the format of protocol buffers (https://protobuf.dev/programming-guides/encoding). */
internal sealed interface ProtoValue {
    class Number(val value: Long) : ProtoValue

    class Bytes(val value: ByteArray) : ProtoValue

    /** Has a type that exports do not use. */
    data object Other : ProtoValue
}

internal fun ProtoValue.toInt(): Int = (this as? ProtoValue.Number ?: throw DamagedExportException()).value.toInt()

internal fun ProtoValue.toBytes(): ByteArray = (this as? ProtoValue.Bytes ?: throw DamagedExportException()).value

/** Reads the fields of a message. The format is small enough to need no library. */
internal class ProtoReader(private val content: ByteArray) {
    private var position = 0

    /** All fields with their numbers, in their order. */
    fun fields(): List<Pair<Int, ProtoValue>> = buildList {
        while (position < content.size) {
            val tag = varint()
            add((tag ushr TYPE_BITS).toInt() to value((tag and TYPE_MASK).toInt()))
        }
    }

    private fun value(type: Int): ProtoValue = when (type) {
        VARINT -> ProtoValue.Number(varint())
        LENGTH_DELIMITED -> ProtoValue.Bytes(bytes(varint()))
        FIXED_64 -> ProtoValue.Other.also { bytes(Long.SIZE_BYTES.toLong()) }
        FIXED_32 -> ProtoValue.Other.also { bytes(Int.SIZE_BYTES.toLong()) }
        else -> throw DamagedExportException()
    }

    private fun bytes(length: Long): ByteArray {
        if (length !in 0..content.size - position) throw DamagedExportException()
        val start = position
        position += length.toInt()
        return content.copyOfRange(start, position)
    }

    /** A number with seven bits in each byte, the lowest first. The eighth bit says that another byte follows. */
    private fun varint(): Long {
        var result = 0L
        for (shift in 0..<Long.SIZE_BITS step VALUE_BITS) {
            if (position == content.size) throw DamagedExportException()
            val byte = content[position++].toLong()
            result = result or (byte and VALUE_MASK shl shift)
            if (byte >= 0) return result
        }
        throw DamagedExportException()
    }

    private companion object {
        const val TYPE_BITS = 3
        const val TYPE_MASK = 7L
        const val VALUE_BITS = 7
        const val VALUE_MASK = 0x7fL
        const val VARINT = 0
        const val FIXED_64 = 1
        const val LENGTH_DELIMITED = 2
        const val FIXED_32 = 5
    }
}
