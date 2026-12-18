package com.lorenzozemp.recur.domain

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The currencies Settings offers besides "Auto", each with the short symbol
 * Recur shows for it.
 *
 * Left to itself Android spells out a currency that isn't the region's own
 * ("USD 15.99" on an Australian phone). The person picked the currency
 * themselves, so the short symbol is clear enough and fits the widgets.
 */
object CurrencyChoices {
    private val shortSymbols = linkedMapOf(
        "USD" to "$", "EUR" to "€", "JPY" to "¥", "GBP" to "£", "CNY" to "¥", "AUD" to "$",
        "CAD" to "$", "CHF" to "CHF", "HKD" to "$", "SGD" to "$", "SEK" to "kr", "KRW" to "₩",
        "NOK" to "kr", "NZD" to "$", "INR" to "₹", "MXN" to "$", "TWD" to "$", "ZAR" to "R",
        "BRL" to "R$", "DKK" to "kr", "PLN" to "zł", "THB" to "฿", "IDR" to "Rp", "MYR" to "RM",
    )

    private const val MAX_PRICE_LIMIT = 99_999_999.0

    // The most a single payment can be. One limit can't suit every currency:
    // 9,999 is plenty in dollars, but an ordinary streaming plan is 17,000 won
    // or 54,000 rupiah. Each step is ten times the last, picked so the limit is
    // worth roughly the same everywhere. The other currencies Recur offers keep 9,999.
    private val higherLimits: Map<String, Double> = buildMap {
        for (code in listOf("CNY", "HKD", "SEK", "NOK", "DKK", "MXN", "ZAR", "BRL", "PLN", "MYR")) put(code, 99_999.0)
        for (code in listOf("JPY", "INR", "TWD", "THB")) put(code, 999_999.0)
        put("KRW", 9_999_999.0)
        put("IDR", MAX_PRICE_LIMIT)
    }

    const val STANDARD_MAX_PRICE = 9_999.0

    /**
     * The highest price the editor accepts in [currency].
     *
     * A currency Recur doesn't offer can only be in use as the region's own
     * under "Auto". Recur can't tell what a unit of it is worth, so it gets
     * the highest limit instead of one that might block ordinary prices.
     */
    fun maxPrice(currency: Currency): Double = when (val code = currency.currencyCode) {
        !in shortSymbols -> MAX_PRICE_LIMIT
        else -> higherLimits[code] ?: STANDARD_MAX_PRICE
    }

    /** The currency for a saved code, or null for "Auto" and for anything Recur doesn't offer. */
    fun find(code: String?): Currency? =
        if (code != null && code in shortSymbols) Currency.getInstance(code) else null

    fun shortSymbol(currency: Currency): String? = shortSymbols[currency.currencyCode]

    /**
     * The symbol as amounts show it. A currency outside the list can still
     * turn up here, as the region's own under "Auto".
     */
    fun symbol(currency: Currency, locale: Locale): String = shortSymbol(currency) ?: currency.getSymbol(locale)

    /**
     * One character to stand for a currency where an icon would go. Those
     * written with letters, like "kr" or "CHF", don't fit, so they get "$".
     */
    fun iconSymbol(currency: Currency): String =
        shortSymbol(currency)?.takeIf { it.length == 1 && !it.single().isLetter() } ?: "$"

    /** Every choice, ordered by its name in the person's language. */
    fun sortedByName(locale: Locale): List<Currency> {
        val names = NameOrdering.forLocale(locale)
        return shortSymbols.keys
            .map { code ->
                val currency = Currency.getInstance(code)
                currency to currency.getDisplayName(locale)
            }
            .sortedWith { a, b -> names.compareInsensitive(a.second, b.second) }
            .map { it.first }
    }
}

/**
 * Formats amounts in the currency chosen in Settings, or the currency of the
 * person's region when that is left on "Auto".
 *
 * Recur stores plain numbers and never converts between currencies, so the
 * currency only decides the symbol and how many decimals to show. The region
 * still decides the separators and which side the symbol goes on.
 */
class MoneyFormatter(private val locale: Locale, chosenCode: String? = null) {
    private val chosen: Currency? = CurrencyChoices.find(chosenCode)

    val currency: Currency = chosen ?: currencyFor(locale)

    private val formatProto: NumberFormat = currencyFormat(currency.defaultFractionDigits)
    private val formatLocal = ThreadLocal.withInitial { formatProto.clone() as NumberFormat }

    fun format(amount: Double): String = formatLocal.get()!!.format(amount)

    // Rounded to the nearest whole unit, for places too narrow for cents.
    private val wholeFormatProto: NumberFormat by lazy(LazyThreadSafetyMode.PUBLICATION) {
        currencyFormat(0).also { it.roundingMode = RoundingMode.HALF_UP }
    }
    private val wholeFormatLocal = ThreadLocal.withInitial { wholeFormatProto.clone() as NumberFormat }

    /** "$87" for 87.41, "$88" for 87.5. */
    fun formatWhole(amount: Double): String = wholeFormatLocal.get()!!.format(amount)

    /** The highest price the editor accepts in this currency. */
    val maxPrice: Double get() = CurrencyChoices.maxPrice(currency)

    /** A zero price as this region types it, used as the price field's hint. */
    val pricePlaceholder: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        SubscriptionDraft.pricePlaceholder(locale, currency.defaultFractionDigits)
    }

    /** False for currencies without cents, such as yen and won. */
    val hasDecimals: Boolean get() = currency.defaultFractionDigits > 0

    /** Keeps typing in the price field to this currency's decimals. See [SubscriptionDraft.limitPriceDecimals]. */
    fun limitPriceDecimals(previous: String, typed: String): String =
        SubscriptionDraft.limitPriceDecimals(previous, typed, locale, currency.defaultFractionDigits)

    private fun currencyFormat(fractionDigits: Int): NumberFormat {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = currency
        // Set by hand: the region's own format keeps its decimals when the
        // currency changes, and yen on an Australian phone must not show cents.
        format.minimumFractionDigits = fractionDigits
        format.maximumFractionDigits = fractionDigits
        val symbol = chosen?.let(CurrencyChoices::shortSymbol)
        if (symbol != null && format is DecimalFormat) {
            format.decimalFormatSymbols = format.decimalFormatSymbols.apply { currencySymbol = symbol }
        }
        return format
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is MoneyFormatter && locale == other.locale && chosen?.currencyCode == other.chosen?.currencyCode)

    override fun hashCode(): Int {
        var result = locale.hashCode()
        result = 31 * result + (chosen?.currencyCode?.hashCode() ?: 0)
        return result
    }

    companion object {
        private data class CacheKey(val locale: Locale, val chosenCode: String?)

        private val cache = ConcurrentHashMap<CacheKey, MoneyFormatter>()

        fun forLocaleAndCode(locale: Locale, chosenCode: String?): MoneyFormatter {
            val normalizedCode = CurrencyChoices.find(chosenCode)?.currencyCode
            return cache.computeIfAbsent(CacheKey(locale, normalizedCode)) { MoneyFormatter(it.locale, it.chosenCode) }
        }

        /** Falls back to Australian dollars when the locale has no region, such as plain "en". */
        fun currencyFor(locale: Locale): Currency =
            runCatching { Currency.getInstance(locale) }.getOrNull() ?: Currency.getInstance("AUD")
    }
}
