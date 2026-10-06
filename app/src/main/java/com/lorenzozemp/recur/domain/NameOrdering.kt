package com.lorenzozemp.recur.domain

import java.text.Collator
import java.util.Locale
import java.util.UUID

/**
 * The two ways Recur compares subscription names, both following the
 * person's language rules.
 */
class NameOrdering(locale: Locale) {
    // PRIMARY ignores case and accents: "netflix", "Netflix" and "Nétflix" tie.
    private val insensitive: Collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }

    // TERTIARY still sorts "apple" next to "Apple", but no longer calls them equal.
    private val standard: Collator = Collator.getInstance(locale).apply { strength = Collator.TERTIARY }

    /** Ignores case and accents. Used wherever names only break a tie. */
    fun compareInsensitive(a: String, b: String): Int = insensitive.compare(a, b)

    /**
     * The order a file manager would use: runs of digits compare as numbers,
     * so "Plan 2" comes before "Plan 10".
     */
    fun compareNatural(a: String, b: String): Int {
        val left = chunks(a)
        val right = chunks(b)
        for (i in 0 until minOf(left.size, right.size)) {
            val l = left[i]
            val r = right[i]
            val result = if (l.first().isDigit() && r.first().isDigit()) {
                compareNumbers(l, r)
            } else {
                standard.compare(l, r)
            }
            if (result != 0) return result
        }
        return left.size.compareTo(right.size)
    }

    /** Splits "Plan 10 Pro" into ["Plan ", "10", " Pro"]. */
    private fun chunks(text: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (character in text) {
            if (current.isNotEmpty() && current.last().isDigit() != character.isDigit()) {
                result += current.toString()
                current.clear()
            }
            current.append(character)
        }
        if (current.isNotEmpty()) result += current.toString()
        return result
    }

    private fun compareNumbers(a: String, b: String): Int {
        val left = a.trimStart('0')
        val right = b.trimStart('0')
        // With leading zeros gone, the longer number is the larger one.
        return if (left.length != right.length) left.length.compareTo(right.length) else left.compareTo(right)
    }
}

/**
 * A fixed order for identifiers, used as the last tie-break so rows with the
 * same name never swap places between refreshes.
 */
internal fun compareIds(a: UUID, b: UUID): Int = a.toString().compareTo(b.toString())
