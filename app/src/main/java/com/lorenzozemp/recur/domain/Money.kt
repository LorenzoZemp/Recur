package com.lorenzozemp.recur.domain

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Formats amounts in the currency of the person's region.
 *
 * Recur stores plain numbers and never converts between currencies, so the
 * region only decides the symbol and how many decimals to show.
 */
class MoneyFormatter(private val locale: Locale) {
    val currency: Currency = currencyFor(locale)

    private val format: NumberFormat = NumberFormat.getCurrencyInstance(locale).also { it.currency = currency }

    fun format(amount: Double): String = format.format(amount)

    // Rounded to the nearest whole unit, for places too narrow for cents.
    private val wholeFormat: NumberFormat = NumberFormat.getCurrencyInstance(locale).also {
        it.currency = currency
        it.maximumFractionDigits = 0
        it.roundingMode = java.math.RoundingMode.HALF_UP
    }

    /** "$87" for 87.41, "$88" for 87.5. */
    fun formatWhole(amount: Double): String = wholeFormat.format(amount)

    /** A zero price as this region types it, used as the price field's hint. */
    val pricePlaceholder: String
        get() = SubscriptionDraft.pricePlaceholder(locale, currency.defaultFractionDigits)

    companion object {
        /** Falls back to Australian dollars when the locale has no region, such as plain "en". */
        fun currencyFor(locale: Locale): Currency =
            runCatching { Currency.getInstance(locale) }.getOrNull() ?: Currency.getInstance("AUD")
    }
}
