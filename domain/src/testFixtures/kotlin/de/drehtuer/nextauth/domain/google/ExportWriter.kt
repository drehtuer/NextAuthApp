package de.drehtuer.nextauth.domain.google

import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64

/** Writes the binary format of protocol buffers, to create exports with made-up keys. */
class ExportWriter {
    private val output = ByteArrayOutputStream()

    fun number(field: Int, value: Long) = apply {
        varint(field * 8L)
        varint(value)
    }

    fun bytes(field: Int, value: ByteArray) = apply {
        varint(field * 8L + 2)
        varint(value.size.toLong())
        output.write(value)
    }

    /** A field of a type that exports do not use, with 8 or 4 bytes. */
    fun fixed(field: Int, size: Int) = apply {
        varint(field * 8L + if (size == 8) 1 else 5)
        output.write(ByteArray(size) { 1 })
    }

    fun toByteArray(): ByteArray = output.toByteArray()

    private fun varint(value: Long) {
        var rest = value
        while (rest and 0x7f.inv() != 0L) {
            output.write((rest and 0x7f or 0x80).toInt())
            rest = rest ushr 7
        }
        output.write(rest.toInt())
    }
}

fun exportedEntry(name: String, issuer: String = "", key: ByteArray = byteArrayOf(1, 2, 3)) =
    ExportWriter().bytes(1, key).bytes(2, name.encodeToByteArray()).bytes(3, issuer.encodeToByteArray())

/** The content of one QR code of an export. */
fun export(vararg entries: ExportWriter, index: Long = 0, count: Long = 1, id: Long = 7): ByteArray =
    ExportWriter().apply { entries.forEach { bytes(1, it.toByteArray()) } }
        .number(2, 1).number(3, count).number(4, index).number(5, id).toByteArray()

fun exportUri(content: ByteArray): String =
    "otpauth-migration://offline?data=" + URLEncoder.encode(Base64.getEncoder().encodeToString(content), "UTF-8")
