package com.blife_os.bisto.core.vault

import java.security.SecureRandom

private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
private const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
private const val DIGITS = "0123456789"
private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.?/|~"
private const val AMBIGUOUS = "il1Lo0O"

private fun pool(source: String, avoidAmbiguous: Boolean): String =
    if (!avoidAmbiguous) source else source.filterNot { AMBIGUOUS.contains(it) }

data class PasswordOptions(
    val length: Int = 20,
    val lowercase: Boolean = true,
    val uppercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    val avoidAmbiguous: Boolean = true
) {
    val alphabetSize: Int
        get() = (if (lowercase) pool(LOWERCASE, avoidAmbiguous).length else 0) +
            (if (uppercase) pool(UPPERCASE, avoidAmbiguous).length else 0) +
            (if (digits) pool(DIGITS, avoidAmbiguous).length else 0) +
            (if (symbols) SYMBOLS.length else 0)

    val hasAnySet: Boolean get() = lowercase || uppercase || digits || symbols
}

/**
 * Passwords are drawn from SecureRandom, one character at a time, then guaranteed to contain at
 * least one character of every selected set. No patterns, no dictionary words, no "replace o with 0".
 */
object PasswordGenerator {

    fun generate(options: PasswordOptions, random: SecureRandom = SecureRandom()): String {
        require(options.hasAnySet) { "pick at least one character set" }
        require(options.length >= 4) { "a generated password needs at least 4 characters" }

        val sets = buildList {
            if (options.lowercase) add(pool(LOWERCASE, options.avoidAmbiguous))
            if (options.uppercase) add(pool(UPPERCASE, options.avoidAmbiguous))
            if (options.digits) add(pool(DIGITS, options.avoidAmbiguous))
            if (options.symbols) add(SYMBOLS)
        }

        val all = sets.joinToString("")
        val chars = ArrayList<Char>(options.length)
        // One from each set first, so a "must contain" rule is satisfied by construction.
        sets.forEach { set -> chars.add(set[random.nextInt(set.length)]) }
        while (chars.size < options.length) {
            chars.add(all[random.nextInt(all.length)])
        }
        // Fisher-Yates, so the guaranteed characters are not always in the same positions.
        for (index in chars.indices.reversed()) {
            val other = random.nextInt(index + 1)
            val tmp = chars[index]
            chars[index] = chars[other]
            chars[other] = tmp
        }
        return chars.joinToString("")
    }

    /** Rough strength in bits: length x log2(alphabet). Good enough to show a number honestly. */
    fun entropyBits(options: PasswordOptions): Int {
        val size = options.alphabetSize
        if (size <= 1) return 0
        return (options.length * (Math.log(size.toDouble()) / Math.log(2.0))).toInt()
    }

}
