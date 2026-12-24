package de.drehtuer.nextauth.vault

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/** The code of RFC 6238 for the key `JBSWY3DPEHPK3PXP` at [seconds], independent of the app's own implementation. */
fun referenceCode(seconds: Long, algorithm: String = "SHA1", digits: Int = 6, period: Long = 30): String {
    val key = "48656c6c6f21deadbeef".hexToByteArray()
    val mac = Mac.getInstance("Hmac$algorithm").apply { init(SecretKeySpec(key, algorithm)) }
    val hash = ByteBuffer.wrap(mac.doFinal(ByteBuffer.allocate(Long.SIZE_BYTES).putLong(seconds / period).array()))
    val offset = hash.get(hash.capacity() - 1).toInt() and 0xf
    val number = hash.getInt(offset) and Int.MAX_VALUE
    return (number % 10.0.pow(digits).toInt()).toString().padStart(digits, '0')
}
