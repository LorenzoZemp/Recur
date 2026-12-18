package com.lorenzozemp.recur.domain

import android.os.Build
import java.text.BreakIterator
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * What the editor form holds while someone is typing.
 *
 * The price stays as the text they entered until Save, so the form can show
 * an error under a half-typed value without touching the saved subscription.
 */
data class SubscriptionDraft(
    val name: String = "",
    val priceText: String = "",
    val startDate: LocalDate,
    val frequency: PaymentFrequency = PaymentFrequency.Monthly,
    val emoji: String = Subscription.DEFAULT_EMOJI,
    val reminderTiming: RenewalReminderTiming = RenewalReminderTiming.PaymentDay,
    val reminderTime: ReminderTime = ReminderTime.Default,
    /** Null while the payment has no end. */
    val endDate: LocalDate? = null,
) {
    val trimmedName: String get() = name.trim()
    val trimmedEmoji: String get() = emoji.trim()

    /**
     * Checks every field at once so the form can show all its messages together.
     * [maxPrice] depends on the currency in use; see [CurrencyChoices.maxPrice].
     */
    fun validation(locale: Locale, maxPrice: Double = CurrencyChoices.STANDARD_MAX_PRICE): Validation {
        val nameError = when {
            trimmedName.isEmpty() -> SubscriptionDraftError.NameRequired
            graphemeCount(trimmedName) > MAX_NAME_LENGTH -> SubscriptionDraftError.NameTooLong
            else -> null
        }
        val price = parsePrice(priceText, locale)
        val priceError = when {
            price == null -> SubscriptionDraftError.InvalidPrice
            price !in 0.0..maxPrice -> SubscriptionDraftError.PriceOutOfRange
            else -> null
        }
        val emojiError = if (isSingleEmoji(trimmedEmoji)) null else SubscriptionDraftError.InvalidEmoji
        // An end before the start would mean no payments at all.
        val endDateError = if (endDate != null && endDate < startDate) SubscriptionDraftError.EndBeforeStart else null
        return Validation(
            price = price.takeIf { priceError == null },
            nameError = nameError,
            priceError = priceError,
            emojiError = emojiError,
            endDateError = endDateError,
        )
    }

    /** The values that are safe to save, or null while any field is invalid. */
    fun validated(locale: Locale, maxPrice: Double = CurrencyChoices.STANDARD_MAX_PRICE): ValidatedSubscriptionDraft? {
        val validation = validation(locale, maxPrice)
        if (!validation.isValid) return null
        return ValidatedSubscriptionDraft(
            name = trimmedName,
            price = validation.price ?: return null,
            startDate = startDate,
            frequency = frequency,
            emoji = trimmedEmoji,
            reminderTiming = reminderTiming,
            reminderTime = reminderTime,
            endDate = endDate,
        )
    }

    data class Validation(
        /** Present only when the price field is valid. */
        val price: Double?,
        val nameError: SubscriptionDraftError?,
        val priceError: SubscriptionDraftError?,
        val emojiError: SubscriptionDraftError?,
        val endDateError: SubscriptionDraftError?,
    ) {
        val isValid: Boolean
            get() = nameError == null && priceError == null && emojiError == null && endDateError == null
    }

    companion object {
        const val MAX_NAME_LENGTH = 26

        private val LINE_BREAKS = Regex("[\\r\\n\\u000B\\u000C\\u0085\\u2028\\u2029]+")
        private val symbolsCache = ConcurrentHashMap<Locale, DecimalFormatSymbols>()

        private fun decimalSymbols(locale: Locale): DecimalFormatSymbols =
            symbolsCache.computeIfAbsent(locale, DecimalFormatSymbols::getInstance)

        /** A draft for editing [subscription], with the price shown the way this locale writes it. */
        fun from(subscription: Subscription, locale: Locale) = SubscriptionDraft(
            name = subscription.name,
            priceText = priceText(subscription.price, locale),
            startDate = subscription.startDate,
            frequency = subscription.frequency,
            emoji = subscription.emoji,
            reminderTiming = subscription.reminderTiming,
            reminderTime = subscription.reminderTime,
            endDate = subscription.endDate,
        )

        /**
         * The stored price with every digit it was saved with, so opening the
         * editor and pressing Save never rounds the amount.
         */
        fun priceText(price: Double, locale: Locale): String {
            val plain = java.math.BigDecimal(price.toString()).stripTrailingZeros().toPlainString()
            return plain.replace('.', decimalSymbols(locale).decimalSeparator)
        }

        /** A zero price the way this locale types it: "0.00", "0,00", or "0" for yen. */
        fun pricePlaceholder(locale: Locale, fractionDigits: Int): String {
            if (fractionDigits <= 0) return "0"
            return "0" + decimalSymbols(locale).decimalSeparator + "0".repeat(fractionDigits)
        }

        /**
         * Refuses an edit that gives the price more decimals than its currency
         * has, so yen takes no decimal point and dollars stop at cents. Returns
         * [typed] when it fits, otherwise [previous], as if the key did nothing.
         *
         * A price saved before the currency changed can already have too many.
         * That one can still be shortened, just not lengthened.
         */
        fun limitPriceDecimals(previous: String, typed: String, locale: Locale, fractionDigits: Int): String {
            val separator = decimalSymbols(locale).decimalSeparator
            val over = excessDecimals(typed, separator, fractionDigits)
            return if (over == 0 || over <= excessDecimals(previous, separator, fractionDigits)) typed else previous
        }

        private fun excessDecimals(text: String, separator: Char, fractionDigits: Int): Int {
            val at = text.indexOf(separator)
            if (at < 0) return 0
            val decimals = text.length - at - 1
            return if (fractionDigits <= 0) decimals + 1 else maxOf(0, decimals - fractionDigits)
        }

        /**
         * Turns pasted text into a single line and trims it to the length
         * limit without cutting an emoji or accented letter in half.
         */
        fun sanitizeNameInput(value: String): String {
            val singleLine = if (containsLineBreak(value)) value.replace(LINE_BREAKS, " ") else value
            return takeGraphemes(singleLine, MAX_NAME_LENGTH)
        }

        private fun containsLineBreak(value: String): Boolean {
            for (i in 0 until value.length) {
                when (value[i]) {
                    '\r', '\n', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029' -> return true
                }
            }
            return false
        }

        /**
         * Reads a price typed with the person's own decimal and grouping
         * marks. Strict on purpose: "12abc" and "1,2,3" are rejected rather
         * than quietly read as 12 and 123.
         */
        fun parsePrice(text: String, locale: Locale): Double? {
            val symbols = decimalSymbols(locale)
            var start = 0
            var end = text.length
            while (start < end && text[start].isWhitespace()) start++
            while (end > start && text[end - 1].isWhitespace()) end--
            if (start >= end) return null

            var negative = false
            val firstChar = text[start]
            if (firstChar == symbols.minusSign || firstChar == '-') {
                negative = true
                start++
            } else if (firstChar == '+') {
                start++
            }
            if (start >= end) return null

            val decimalSeparator = symbols.decimalSeparator
            var decimalIndex = -1
            for (i in start until end) {
                if (text[i] == decimalSeparator) {
                    if (decimalIndex >= 0) return null
                    decimalIndex = i
                }
            }

            val wholeStart = start
            val wholeEnd = if (decimalIndex >= 0) decimalIndex else end
            val fracStart = if (decimalIndex >= 0) decimalIndex + 1 else 0
            val fracEnd = if (decimalIndex >= 0) end else 0

            if (decimalIndex >= 0 && fracStart >= fracEnd) return null
            if (wholeStart >= wholeEnd && fracStart >= fracEnd) return null
            for (i in fracStart until fracEnd) {
                if (!text[i].isDigit()) return null
            }

            val grouping = symbols.groupingSeparator
            val numberBuilder = StringBuilder((wholeEnd - wholeStart) + (fracEnd - fracStart) + 2)

            if (wholeStart < wholeEnd) {
                var groupCount = 0
                var firstGroupLen = 0
                var currentGroupLen = 0
                var allTailThree = true
                var allMiddleTwo = true

                for (i in wholeStart until wholeEnd) {
                    val c = text[i]
                    if (c == grouping || (grouping.isSpaceLike() && c.isSpaceLike())) {
                        if (currentGroupLen == 0) return null
                        if (groupCount == 0) {
                            firstGroupLen = currentGroupLen
                        } else {
                            if (currentGroupLen != 3) allTailThree = false
                            if (currentGroupLen != 2) allMiddleTwo = false
                        }
                        groupCount++
                        currentGroupLen = 0
                    } else if (c.isDigit()) {
                        currentGroupLen++
                        numberBuilder.append(('0'.code + Character.digit(c, 10)).toChar())
                    } else {
                        return null
                    }
                }

                if (groupCount > 0) {
                    if (currentGroupLen != 3) return null
                    val totalGroups = groupCount + 1
                    val standard = firstGroupLen in 1..3 && allTailThree
                    // Indian numbering groups the last three digits, then pairs: 1,00,000 or 12,34,567.
                    val indian = locale.country.equals("IN", ignoreCase = true) &&
                        totalGroups >= 3 &&
                        firstGroupLen in 1..2 &&
                        allMiddleTwo
                    if (!standard && !indian) return null
                }
            } else {
                numberBuilder.append('0')
            }

            numberBuilder.append('.')
            if (fracStart < fracEnd) {
                for (i in fracStart until fracEnd) {
                    numberBuilder.append(('0'.code + Character.digit(text[i], 10)).toChar())
                }
            } else {
                numberBuilder.append('0')
            }

            val value = numberBuilder.toString().toBigDecimalOrNull()?.toDouble() ?: return null
            if (!value.isFinite()) return null
            return if (negative) -value else value
        }

        /**
         * True for exactly one emoji as a person sees it. A family emoji is
         * several code points joined together but still counts as one.
         */
        fun isSingleEmoji(value: String): Boolean {
            if (graphemeCount(value) != 1) return false
            var hasEmoji = false
            var showsAsEmoji = false
            var i = 0
            while (i < value.length) {
                val codePoint = Character.codePointAt(value, i)
                if (!hasEmoji && isEmojiCodePoint(codePoint)) hasEmoji = true
                // Digits and '#' are technically emoji bases, so one of these has
                // to be present before plain text like "1" counts as an emoji.
                if (!showsAsEmoji && (isEmojiPresentationCodePoint(codePoint) ||
                        codePoint == VARIATION_SELECTOR_16 ||
                        codePoint == COMBINING_KEYCAP ||
                        codePoint == ZERO_WIDTH_JOINER)
                ) {
                    showsAsEmoji = true
                }
                if (hasEmoji && showsAsEmoji) return true
                i += Character.charCount(codePoint)
            }
            return false
        }

        // Android only exposes Unicode's emoji data from Android 16 (API 36).
        // Older versions use the hand-written ranges below, which cover the
        // emoji blocks and may accept a few rare pictographs that are not emoji.
        private fun isEmojiCodePoint(codePoint: Int): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                Character.isEmoji(codePoint)
            } else {
                codePoint in EMOJI_BASE_RANGES || codePoint in '0'.code..'9'.code ||
                    codePoint == '#'.code || codePoint == '*'.code
            }

        private fun isEmojiPresentationCodePoint(codePoint: Int): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                Character.isEmojiPresentation(codePoint)
            } else {
                codePoint in EMOJI_PRESENTATION_RANGES
            }

        private operator fun List<IntRange>.contains(codePoint: Int): Boolean = any { codePoint in it }

        /** Code points that are emoji, whether or not they show as one by default. */
        private val EMOJI_BASE_RANGES = listOf(
            0x00A9..0x00A9, 0x00AE..0x00AE, 0x203C..0x203C, 0x2049..0x2049, 0x2122..0x2122, 0x2139..0x2139,
            0x2194..0x21AA, 0x231A..0x23FF, 0x24C2..0x24C2, 0x25AA..0x25FE, 0x2600..0x27BF,
            0x2934..0x2935, 0x2B05..0x2B55, 0x3030..0x3030, 0x303D..0x303D, 0x3297..0x3299,
            0x1F000..0x1FAFF,
        )

        /** Code points that show as a coloured emoji without a variation selector. */
        private val EMOJI_PRESENTATION_RANGES = listOf(
            0x231A..0x231B, 0x23E9..0x23EC, 0x23F0..0x23F0, 0x23F3..0x23F3, 0x25FD..0x25FE,
            0x2614..0x2615, 0x2648..0x2653, 0x267F..0x267F, 0x2693..0x2693, 0x26A1..0x26A1,
            0x26AA..0x26AB, 0x26BD..0x26BE, 0x26C4..0x26C5, 0x26CE..0x26CE, 0x26D4..0x26D4,
            0x26EA..0x26EA, 0x26F2..0x26F3, 0x26F5..0x26F5, 0x26FA..0x26FA, 0x26FD..0x26FD,
            0x2705..0x2705, 0x270A..0x270B, 0x2728..0x2728, 0x274C..0x274C, 0x274E..0x274E,
            0x2753..0x2755, 0x2757..0x2757, 0x2795..0x2797, 0x27B0..0x27B0, 0x27BF..0x27BF,
            0x2B1B..0x2B1C, 0x2B50..0x2B50, 0x2B55..0x2B55, 0x1F000..0x1FAFF,
        )

        private const val VARIATION_SELECTOR_16 = 0xFE0F
        private const val COMBINING_KEYCAP = 0x20E3
        private const val ZERO_WIDTH_JOINER = 0x200D

        private fun Char.isSpaceLike() = this == ' ' || this == ' ' || this == ' '

        private fun isPlainAscii(text: String): Boolean {
            for (i in 0 until text.length) {
                val c = text[i]
                if (c.code >= 128 || c == '\r' || c == '\n') return false
            }
            return true
        }

        private fun graphemeCount(text: String): Int {
            if (text.isEmpty()) return 0
            if (isPlainAscii(text)) return text.length
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(text)
            var count = 0
            while (iterator.next() != BreakIterator.DONE) count++
            return count
        }

        private fun takeGraphemes(text: String, maxCount: Int): String {
            if (text.isEmpty() || maxCount <= 0) return ""
            if (isPlainAscii(text)) {
                return if (text.length <= maxCount) text else text.substring(0, maxCount)
            }
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(text)
            var count = 0
            var end = iterator.first()
            while (count < maxCount) {
                val next = iterator.next()
                if (next == BreakIterator.DONE) return text
                end = next
                count++
            }
            return if (end >= text.length) text else text.substring(0, end)
        }
    }
}

/** A draft that passed validation, with its values normalised for saving. */
data class ValidatedSubscriptionDraft(
    val name: String,
    val price: Double,
    val startDate: LocalDate,
    val frequency: PaymentFrequency,
    val emoji: String,
    val reminderTiming: RenewalReminderTiming,
    val reminderTime: ReminderTime,
    val endDate: LocalDate?,
)

/** What can be wrong with a draft. The editor turns each into a message. */
enum class SubscriptionDraftError {
    NameRequired,
    NameTooLong,
    InvalidPrice,
    PriceOutOfRange,
    InvalidEmoji,
    EndBeforeStart,
}
