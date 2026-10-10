package com.lorenzozemp.recur.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MoneyFormatterTest {
    private val australia = Locale.forLanguageTag("en-AU")

    @Test fun autoFollowsTheRegionAndFallsBackToAustralianDollars() {
        assertEquals("AUD", MoneyFormatter(australia).currency.currencyCode)
        assertEquals("EUR", MoneyFormatter(Locale.GERMANY).currency.currencyCode)
        assertEquals("AUD", MoneyFormatter(Locale.ENGLISH).currency.currencyCode)
    }

    @Test fun chosenCurrencyUsesItsShortSymbolWhateverTheRegion() {
        assertEquals("฿15.99", MoneyFormatter(australia, "THB").format(15.99))
        assertEquals("$15.99", MoneyFormatter(australia, "USD").format(15.99))
        assertEquals("€1,552", MoneyFormatter(australia, "EUR").formatWhole(1552.46))
    }

    @Test fun chosenCurrencyDecidesTheDecimalsAndTheRegionTheSeparators() {
        val yen = MoneyFormatter(australia, "JPY")
        assertEquals("¥1,599", yen.format(1599.0))
        assertEquals("0", yen.pricePlaceholder)

        // Germany writes the symbol after the amount and uses a decimal comma.
        assertEquals("15,99\u00A0฿", MoneyFormatter(Locale.GERMANY, "THB").format(15.99))
        // A yen region showing dollars gains the cents its own currency lacks.
        assertEquals("$15.99", MoneyFormatter(Locale.JAPAN, "USD").format(15.99))
    }

    @Test fun thePriceLimitGrowsOnlyForCurrenciesWithSmallUnits() {
        fun limit(code: String) = CurrencyChoices.maxPrice(java.util.Currency.getInstance(code))
        // A unit worth about a dollar keeps the original limit.
        for (code in listOf("USD", "AUD", "EUR", "GBP", "CHF", "CAD", "NZD", "SGD")) assertEquals(code, 9_999.0, limit(code), 0.0)
        assertEquals(99_999.0, limit("SEK"), 0.0)
        assertEquals(999_999.0, limit("JPY"), 0.0)
        assertEquals(9_999_999.0, limit("KRW"), 0.0)
        assertEquals(99_999_999.0, limit("IDR"), 0.0)
        // Every currency in the picker has a limit of at least the original.
        for (currency in CurrencyChoices.sortedByName(australia)) assertTrue(currency.currencyCode, CurrencyChoices.maxPrice(currency) >= 9_999.0)
    }

    @Test fun aRegionalCurrencyRecurDoesNotOfferIsNeverBlockedByALowLimit() {
        // Vietnamese dong only turns up under "Auto"; a coffee subscription there costs tens of thousands.
        val vietnam = MoneyFormatter(Locale.forLanguageTag("vi-VN"))
        assertEquals("VND", vietnam.currency.currencyCode)
        assertEquals(99_999_999.0, vietnam.maxPrice, 0.0)
    }

    @Test fun aCodeRecurDoesNotOfferReadsAsAuto() {
        assertNull(CurrencyChoices.find("XXX"))
        assertNull(CurrencyChoices.find("not a code"))
        assertEquals("AUD", MoneyFormatter(australia, "XXX").currency.currencyCode)
        assertEquals("$15.99", MoneyFormatter(australia, "XXX").format(15.99))
    }

    @Test fun iconSymbolIsOneCharacterAndFallsBackToADollarSign() {
        fun icon(code: String) = CurrencyChoices.iconSymbol(java.util.Currency.getInstance(code))

        assertEquals("฿", icon("THB"))
        assertEquals("€", icon("EUR"))
        // Written with letters, so they would not read as an icon.
        assertEquals("$", icon("CHF"))
        assertEquals("$", icon("SEK"))
        assertEquals("$", icon("ZAR"))
        // Not offered in Settings, but can be the region's currency under Auto.
        assertEquals("$", icon("VND"))
    }

    @Test fun choicesIncludeBahtAndAreSortedByName() {
        val names = CurrencyChoices.sortedByName(australia).map { it.getDisplayName(australia) }

        assertEquals(24, names.size)
        assertEquals(names.sortedBy { it.lowercase() }, names)
        assertEquals(1, names.count { it.contains("Baht") })
    }
}
