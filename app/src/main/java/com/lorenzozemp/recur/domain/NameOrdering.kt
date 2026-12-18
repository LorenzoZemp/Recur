package com.lorenzozemp.recur.domain

import java.text.Collator
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The two ways Recur compares subscription names, both following the
 * person's language rules.
 */
class NameOrdering(locale: Locale) {
    private class Collators(locale: Locale) {
        // PRIMARY ignores case and accents: "netflix", "Netflix" and "Nétflix" tie.
        val insensitive: Collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }

        // TERTIARY still sorts "apple" next to "Apple", but no longer calls them equal.
        val standard: Collator = Collator.getInstance(locale).apply { strength = Collator.TERTIARY }
    }

    private val collators = collatorCache.computeIfAbsent(locale) { Collators(it) }

    /** Ignores case and accents. Used wherever names only break a tie. */
    fun compareInsensitive(a: String, b: String): Int {
        if (a === b) return 0
        return collators.insensitive.compare(a, b)
    }

    /**
     * The order a file manager would use: runs of digits compare as numbers,
     * so "Plan 2" comes before "Plan 10".
     */
    fun compareNatural(a: String, b: String): Int {
        if (a === b) return 0
        val lenA = a.length
        val lenB = b.length
        if (lenA == 0 || lenB == 0) return lenA.compareTo(lenB)

        var i = 0
        var j = 0
        val minLen = minOf(lenA, lenB)
        var prefix = 0
        while (prefix < minLen) {
            val ca = a[prefix]
            val cb = b[prefix]
            if (ca != cb || ca.code >= 128) break
            prefix++
        }
        if (prefix == lenA && prefix == lenB) return 0
        if (prefix > 0) {
            val lastIsDigit = a[prefix - 1].isDigit()
            val atBoundary =
                (prefix == lenA || a[prefix].isDigit() != lastIsDigit) &&
                    (prefix == lenB || b[prefix].isDigit() != lastIsDigit)
            if (atBoundary &&
                (prefix == lenA || a[prefix].code < 128) &&
                (prefix == lenB || b[prefix].code < 128)
            ) {
                i = prefix
                j = prefix
            } else {
                var back = prefix - 1
                while (back > 0 && a[back - 1].isDigit() == lastIsDigit) back--
                i = back
                j = back
            }
        }

        while (i < lenA && j < lenB) {
            val isDigitA = a[i].isDigit()
            var endA = i + 1
            while (endA < lenA && a[endA].isDigit() == isDigitA) endA++

            val isDigitB = b[j].isDigit()
            var endB = j + 1
            while (endB < lenB && b[endB].isDigit() == isDigitB) endB++

            val result = if (isDigitA && isDigitB) {
                compareNumberSlices(a, i, endA, b, j, endB)
            } else {
                compareTextSlices(a, i, endA, b, j, endB)
            }
            if (result != 0) return result

            i = endA
            j = endB
        }

        return when {
            i < lenA -> 1
            j < lenB -> -1
            else -> 0
        }
    }

    private fun compareTextSlices(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        val lenA = endA - startA
        val lenB = endB - startB
        if (lenA == lenB && a.regionMatches(startA, b, startB, lenA, ignoreCase = false)) {
            return 0
        }
        return collators.standard.compare(a.substring(startA, endA), b.substring(startB, endB))
    }

    private fun compareNumberSlices(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        var za = startA
        while (za < endA && a[za] == '0') za++
        var zb = startB
        while (zb < endB && b[zb] == '0') zb++

        val remA = endA - za
        val remB = endB - zb
        if (remA != remB) return remA.compareTo(remB)

        for (k in 0 until remA) {
            val ca = a[za + k]
            val cb = b[zb + k]
            if (ca != cb) return ca.compareTo(cb)
        }
        return 0
    }

    companion object {
        private val collatorCache = ConcurrentHashMap<Locale, Collators>()
        private val instanceCache = ConcurrentHashMap<Locale, NameOrdering>()

        fun forLocale(locale: Locale): NameOrdering =
            instanceCache.computeIfAbsent(locale) { NameOrdering(it) }
    }
}

/**
 * A fixed order for identifiers, used as the last tie-break so rows with the
 * same name never swap places between refreshes.
 */
internal fun compareIds(a: UUID, b: UUID): Int {
    val msb = java.lang.Long.compareUnsigned(a.mostSignificantBits, b.mostSignificantBits)
    return if (msb != 0) msb else java.lang.Long.compareUnsigned(a.leastSignificantBits, b.leastSignificantBits)
}
