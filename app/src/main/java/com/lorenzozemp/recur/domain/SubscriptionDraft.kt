package com.lorenzozemp.recur.domain

import android.os.Build
import java.math.BigDecimal
import java.text.BreakIterator
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale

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
        val firstError: SubscriptionDraftError? get() = nameError ?: priceError ?: emojiError ?: endDateError
        val isValid: Boolean get() = firstError == null
    }

    companion object {
        const val MAX_NAME_LENGTH = 26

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
            val plain = BigDecimal(price.toString()).stripTrailingZeros().toPlainString()
            return plain.replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)
        }

        /** A zero price the way this locale types it: "0.00", "0,00", or "0" for yen. */
        fun pricePlaceholder(locale: Locale, fractionDigits: Int): String {
            if (fractionDigits <= 0) return "0"
            return "0" + DecimalFormatSymbols.getInstance(locale).decimalSeparator + "0".repeat(fractionDigits)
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
            val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
            // How many characters go past what the currency allows. Without decimals, the separator itself is one.
            fun excess(text: String): Int {
                val at = text.indexOf(separator)
                if (at < 0) return 0
                val decimals = text.length - at - 1
                return if (fractionDigits <= 0) decimals + 1 else maxOf(0, decimals - fractionDigits)
            }
            val over = excess(typed)
            return if (over == 0 || over <= excess(previous)) typed else previous
        }

        /**
         * Turns pasted text into a single line and trims it to the length
         * limit without cutting an emoji or accented letter in half.
         */
        fun sanitizeNameInput(value: String): String {
            val singleLine = value.replace(Regex("[\\r\\n\\u000B\\u000C\\u0085\\u2028\\u2029]+"), " ")
            return graphemes(singleLine).take(MAX_NAME_LENGTH).joinToString("")
        }

        /**
         * Reads a price typed with the person's own decimal and grouping
         * marks. Strict on purpose: "12abc" and "1,2,3" are rejected rather
         * than quietly read as 12 and 123.
         */
        fun parsePrice(text: String, locale: Locale): Double? {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            var body = text.trim()
            if (body.isEmpty()) return null

            var negative = false
            if (body.first() == symbols.minusSign || body.first() == '-') {
                negative = true
                body = body.drop(1)
            } else if (body.first() == '+') {
                body = body.drop(1)
            }

            val parts = body.split(symbols.decimalSeparator)
            if (parts.size > 2) return null
            val whole = parts[0]
            val fraction = parts.getOrElse(1) { "" }
            if (parts.size == 2 && fraction.isEmpty()) return null
            if (whole.isEmpty() && fraction.isEmpty()) return null
            if (!fraction.all(Char::isDigit)) return null

            // Some locales group with a narrow or non-breaking space; accept
            // either so a pasted "1 234,50" works whichever one was copied.
            val grouping = symbols.groupingSeparator
            val isGrouping = { c: Char -> c == grouping || (grouping.isSpaceLike() && c.isSpaceLike()) }
            val wholeDigits = if (whole.any(isGrouping)) {
                val groups = whole.split(*whole.filter(isGrouping).toSet().toCharArray())
                val standard = groups.first().length in 1..3 && groups.drop(1).all { it.length == 3 }
                // Indian numbering groups the last three digits, then pairs: 1,00,000 or 12,34,567.
                val indian = locale.country.equals("IN", ignoreCase = true) &&
                    groups.size >= 3 &&
                    groups.first().length in 1..2 &&
                    groups.last().length == 3 &&
                    groups.drop(1).dropLast(1).all { it.length == 2 }
                val wellFormed = standard || indian
                if (!wellFormed || !groups.all { it.all(Char::isDigit) }) return null
                groups.joinToString("")
            } else {
                if (!whole.all(Char::isDigit)) return null
                whole
            }

            val digits = { s: String -> s.map { Character.digit(it, 10) }.joinToString("") }
            val number = "${digits(wholeDigits).ifEmpty { "0" }}.${digits(fraction).ifEmpty { "0" }}"
            val value = number.toBigDecimalOrNull()?.toDouble() ?: return null
            if (!value.isFinite()) return null
            return if (negative) -value else value
        }

        /**
         * True for exactly one emoji as a person sees it. A family emoji is
         * several code points joined together but still counts as one.
         */
        fun isSingleEmoji(value: String): Boolean {
            if (graphemeCount(value) != 1) return false
            val codePoints = value.codePoints().toArray()
            val hasEmoji = codePoints.any(::isEmojiCodePoint)
            // Digits and '#' are technically emoji bases, so one of these has
            // to be present before plain text like "1" counts as an emoji.
            val showsAsEmoji = codePoints.any {
                isEmojiPresentationCodePoint(it) ||
                    it == VARIATION_SELECTOR_16 || it == COMBINING_KEYCAP || it == ZERO_WIDTH_JOINER
            }
            return hasEmoji && showsAsEmoji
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

        private fun graphemeCount(text: String): Int = graphemes(text).size

        /** Splits text into the characters a person would count, not code units. */
        private fun graphemes(text: String): List<String> {
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(text)
            val result = mutableListOf<String>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                result += text.substring(start, end)
                start = end
                end = iterator.next()
            }
            return result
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
