package de.drehtuer.nextauth.vault

import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal const val LAST_FIELD: Byte = 0
private const val SHORT_MASK = 0xFFFF

/** A field of the header of a KeePass file. */
internal class KdbxField(val number: Byte, val content: ByteArray)

/**
 * Reads the fields of a header up to the last one, or to where the file ends too early. Afterwards, the position is
 * behind them.
 *
 * @param hasShortSizes whether the file is older than KDBX 4
 */
internal fun ByteBuffer.readFields(hasShortSizes: Boolean): List<KdbxField> = buildList {
    readWhileComplete {
        val number = get()
        add(KdbxField(number, read(if (hasShortSizes) getShort().toInt() and SHORT_MASK else getInt())))
        number != LAST_FIELD
    }
}

/** The names and values in a field about the key derivation: after a version, each of them has a type and two sizes. */
internal fun KdbxField.namedNumbers(): List<Pair<String, ULong>> = buildList {
    val buffer = content.littleEndian()
    readWhileComplete {
        if (isEmpty()) buffer.getShort()
        val isValue = buffer.get() != LAST_FIELD
        if (isValue) add(buffer.read(buffer.getInt()).decodeToString() to buffer.read(buffer.getInt()).toNumber())
        isValue
    }
}

/** The first eight bytes as a number. */
internal fun ByteArray.toNumber(): ULong =
    take(ULong.SIZE_BYTES).foldRight(0UL) { byte, number -> (number shl Byte.SIZE_BITS) or byte.toUByte().toULong() }

internal fun ByteArray.littleEndian(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

private fun readWhileComplete(read: () -> Boolean) {
    var goesOn = true
    while (goesOn) {
        goesOn = try {
            read()
        } catch (_: BufferUnderflowException) {
            // What follows is missing.
            false
        }
    }
}

private fun ByteBuffer.read(size: Int) = ByteArray(size.coerceIn(0, remaining() + 1)).also { get(it) }
