package com.lorenzozemp.recur.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/** Editor input validation and how drafts round-trip stored values. */
class SubscriptionDraftTest {
    private val locale = Locale.US
    private val start = date(2026, 8, 2)

    private fun validDraft() = SubscriptionDraft(name = "Example", priceText = "9.99", startDate = start)

    @Test fun nameBoundaries() {
        assertFalse(validDraft().copy(name = "   ").validation(locale).isValid)
        assertEquals(SubscriptionDraftError.NameRequired, validDraft().copy(name = "   ").validation(locale).nameError)
        assertNull(validDraft().copy(name = "a".repeat(SubscriptionDraft.MAX_NAME_LENGTH)).validation(locale).nameError)
        assertEquals(
            SubscriptionDraftError.NameTooLong,
            validDraft().copy(name = "a".repeat(SubscriptionDraft.MAX_NAME_LENGTH + 1)).validation(locale).nameError,
        )
    }

    @Test fun priceBoundariesAndMalformedInput() {
        for (valid in listOf("0", "0.00", "9999", "9,999", ".5")) {
            assertNull(valid, validDraft().copy(priceText = valid).validation(locale).priceError)
        }
        for (invalid in listOf("-0.01", "9999.01", "12abc", "1,2,3", "NaN", "∞", "", "12.", "1.2.3")) {
            assertNotNull(invalid, validDraft().copy(priceText = invalid).validation(locale).priceError)
        }
    }

    @Test fun thePriceLimitIsTheOneForTheCurrencyInUse() {
        val streamingInWon = validDraft().copy(priceText = "17000")
        assertEquals(SubscriptionDraftError.PriceOutOfRange, streamingInWon.validation(locale).priceError)
        assertNull(streamingInWon.validation(locale, maxPrice = 9_999_999.0).priceError)
        assertEquals(17_000.0, streamingInWon.validated(locale, maxPrice = 9_999_999.0)?.price)
        assertEquals(
            SubscriptionDraftError.PriceOutOfRange,
            validDraft().copy(priceText = "10000000").validation(locale, maxPrice = 9_999_999.0).priceError,
        )
    }

    @Test fun localeDecimalSeparators() {
        val validated = validDraft().copy(priceText = "12,50").validated(Locale.FRANCE)
        assertEquals(12.5, validated?.price)
        assertEquals(1234.5, SubscriptionDraft.parsePrice("1 234,5", Locale.FRANCE))
    }

    @Test fun indianDigitGroupingIsAcceptedForIndianLocales() {
        val india = Locale.Builder().setLanguage("en").setRegion("IN").build()
        assertEquals(100_000.0, SubscriptionDraft.parsePrice("1,00,000", india))
        assertEquals(1_234_567.5, SubscriptionDraft.parsePrice("12,34,567.50", india))
        assertEquals(1_234_567.0, SubscriptionDraft.parsePrice("1,234,567", india))
        assertNull(SubscriptionDraft.parsePrice("1,2,3", india))
        assertNull(SubscriptionDraft.parsePrice("1,00,000", Locale.US))
    }

    /** The price field refuses decimals the currency doesn't have. */
    @Test fun priceDecimalsFollowTheCurrency() {
        val limit = { previous: String, typed: String, digits: Int, locale: Locale ->
            SubscriptionDraft.limitPriceDecimals(previous, typed, locale, digits)
        }
        // Yen: no decimal point, wherever it's typed or pasted. Grouping still works.
        assertEquals("1500", limit("1500", "1500.", 0, locale))
        assertEquals("1500", limit("1500", "15.00", 0, locale))
        assertEquals("", limit("", "1500.50", 0, locale))
        assertEquals("1,500", limit("1,500", "1,500", 0, locale))
        assertEquals("1.500", limit("1.50", "1.500", 0, Locale.GERMANY))
        assertEquals("1.500", limit("1.500", "1.500,", 0, Locale.GERMANY))
        // Dollars stop at cents.
        assertEquals("9.99", limit("9.99", "9.999", 2, locale))
        assertEquals("9.99", limit("9.99", "9.599", 2, locale))
        assertEquals("9.9", limit("9.", "9.9", 2, locale))
        assertEquals("9,99", limit("9,9", "9,99", 2, Locale.GERMANY))
        // Saved as 1500.5 before the currency became yen: it can shrink, not grow.
        assertEquals("150.5", limit("1500.5", "150.5", 0, locale))
        assertEquals("1500.", limit("1500.5", "1500.", 0, locale))
        assertEquals("1500.5", limit("1500.5", "1500.55", 0, locale))
    }

    @Test fun editDraftSeedsAndValidatesReminderSettings() {
        val subscription = testSubscription(
            name = "Example", price = 9.99, startDate = start,
            reminderTiming = RenewalReminderTiming.OneDayBefore, reminderTime = ReminderTime(18, 15),
        )
        val validated = SubscriptionDraft.from(subscription, locale).validated(locale)
        assertEquals(RenewalReminderTiming.OneDayBefore, validated?.reminderTiming)
        assertEquals(ReminderTime(18, 15), validated?.reminderTime)
    }

    @Test fun sanitizeNameInputCollapsesNewlinesAndLimitsWholeCharacters() {
        assertEquals("Streaming Service Plan", SubscriptionDraft.sanitizeNameInput("Streaming\r\nService\n\nPlan"))
        // A skin-tone emoji is several code units but one character to a person.
        assertEquals(
            "👍🏽".repeat(SubscriptionDraft.MAX_NAME_LENGTH),
            SubscriptionDraft.sanitizeNameInput("👍🏽".repeat(SubscriptionDraft.MAX_NAME_LENGTH + 1)),
        )
    }

    /** Editing shows the stored price with the digits it was saved with. */
    @Test fun editDraftRoundTripsStoredPrice() {
        for ((price, text) in listOf(9.99 to "9.99", 1.234 to "1.234", 10.0 to "10", 1250.0 to "1250")) {
            val draft = SubscriptionDraft.from(testSubscription(price = price, startDate = start), locale)
            assertEquals(text, draft.priceText)
            assertEquals(price, draft.validated(locale)?.price)
        }
        assertEquals("9,99", SubscriptionDraft.priceText(9.99, Locale.GERMANY))
    }

    @Test fun emojiFieldAcceptsExactlyOneEmoji() {
        for (emoji in listOf("😀", "🇦🇺", "👍🏽", "👨‍👩‍👧‍👦", "1️⃣", "☁️")) {
            assertEquals(emoji, true, SubscriptionDraft.isSingleEmoji(emoji))
        }
        for (notEmoji in listOf("", "A", "1", "😀😀", "hello", "A️")) {
            assertEquals(notEmoji, false, SubscriptionDraft.isSingleEmoji(notEmoji))
        }
    }

    @Test fun pricePlaceholderFollowsTheCurrency() {
        assertEquals("0.00", SubscriptionDraft.pricePlaceholder(Locale.US, 2))
        assertEquals("0,00", SubscriptionDraft.pricePlaceholder(Locale.GERMANY, 2))
        assertEquals("0", SubscriptionDraft.pricePlaceholder(Locale.JAPAN, 0))
    }
}
