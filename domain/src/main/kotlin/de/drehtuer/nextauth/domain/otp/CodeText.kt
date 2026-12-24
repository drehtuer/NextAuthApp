package de.drehtuer.nextauth.domain.otp

/** The digits of a [code] in two groups, which are easier to read, for example `123 456`. */
fun groupedForReading(code: String): String {
    val middle = code.length / 2
    return "${code.take(middle)} ${code.drop(middle)}"
}
