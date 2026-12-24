package de.drehtuer.nextauth.domain.otp

import kotlin.random.Random
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class Base32Test {
    /** RFC 4648, section 10. */
    @ParameterizedTest
    @CsvSource(
        "f, MY======",
        "fo, MZXQ====",
        "foo, MZXW6===",
        "foob, MZXW6YQ=",
        "fooba, MZXW6YTB",
        "foobar, MZXW6YTBOI======",
    )
    fun `the test vectors of RFC 4648 are decoded and encoded`(text: String, base32: String) {
        val unpadded = base32.trimEnd('=')
        assertEquals(text, Base32.decode(base32)?.decodeToString())
        assertEquals(text, Base32.decode(unpadded)?.decodeToString())
        assertEquals(unpadded, Base32.encode(text.encodeToByteArray()))
    }

    @ParameterizedTest
    @ValueSource(
        strings = ["jbsw y3dp ehpk 3pxp", " JBSWY3DP\tEHPK3PXP\n", "JbSwY3dPeHpK3pXp", "JBSWY3DP\u00a0EHPK3PXP"],
    )
    fun `spaces and lower case are accepted`(base32: String) {
        assertContentEquals(Base32.decode("JBSWY3DPEHPK3PXP"), Base32.decode(base32))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "  ", "====", "JBSW0", "JBSW1", "JBSW8", "JBSW-Y3DP", "JBSWÄ", "MY==MY==", "MZXWſ"])
    fun `other characters and texts without content are rejected`(base32: String) {
        assertNull(Base32.decode(base32))
    }

    @ParameterizedTest
    @ValueSource(strings = ["J", "JBS", "JBSWY3", "JBSWY3DPE"])
    fun `texts of an impossible length are rejected`(base32: String) {
        assertNull(Base32.decode(base32))
    }

    /** Some providers create keys from random letters. Other authenticators ignore the surplus bits too. */
    @Test
    fun `surplus bits at the end are ignored`() {
        assertContentEquals(Base32.decode("MY"), Base32.decode("MZ"))
    }

    @Test
    fun `decoding returns what was encoded`() {
        val random = Random(1)
        for (length in 1..64) {
            val bytes = random.nextBytes(length)
            assertContentEquals(bytes, Base32.decode(Base32.encode(bytes)))
        }
    }
}
