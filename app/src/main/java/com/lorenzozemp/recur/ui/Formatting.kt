package com.lorenzozemp.recur.ui

import android.text.format.DateFormat
import androidx.annotation.StringRes
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.ReminderTime
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.SubscriptionDraftError
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Date formats written as "which parts to show" rather than a fixed pattern,
 * so each region gets its own order: "8 Oct" in Australia, "Oct 8" in the US.
 */
class DateFormats(private val locale: Locale) {
    // Android picks the pattern for the region ("d MMM" or "MMM d") from the list of parts.
    private fun parts(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    private val dayMonthShort by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("MMMd") }
    private val dayMonthWide by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("MMMMd") }
    private val full by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("yMMMMd") }
    private val weekdayDayMonth by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("EEEMMMd") }
    private val weekdayFull by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("EEEEMMMMd") }
    private val monthName by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("LLLL") }
    private val monthYear by lazy(LazyThreadSafetyMode.PUBLICATION) { parts("yMMMM") }
    private val time by lazy(LazyThreadSafetyMode.PUBLICATION) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    }

    /** "8 Oct" */
    fun dayMonthShort(date: LocalDate): String = dayMonthShort.format(date)
    /** "31 October" */
    fun dayMonthWide(date: LocalDate): String = dayMonthWide.format(date)
    /** "6 October 2026" */
    fun full(date: LocalDate): String = full.format(date)
    /** "Tue, 6 Oct" */
    fun weekdayDayMonth(date: LocalDate): String = weekdayDayMonth.format(date)
    /** "Tuesday, 6 October" */
    fun weekdayFull(date: LocalDate): String = weekdayFull.format(date)
    /** "October" */
    fun monthName(month: YearMonth): String = monthName.format(month.atDay(1))
    /** "October 2026" */
    fun monthYear(month: YearMonth): String = monthYear.format(month.atDay(1))
    /** "9:00 am" or "09:00", following the region. */
    fun time(time: ReminderTime): String = this.time.format(LocalTime.of(time.hour, time.minute))

    companion object {
        private val cache = ConcurrentHashMap<Locale, DateFormats>()

        fun forLocale(locale: Locale): DateFormats = cache.computeIfAbsent(locale, ::DateFormats)
    }
}

@get:StringRes
val PaymentFrequency.titleRes: Int
    get() = when (this) {
        PaymentFrequency.Weekly -> R.string.frequency_weekly
        PaymentFrequency.Fortnightly -> R.string.frequency_fortnightly
        PaymentFrequency.Monthly -> R.string.frequency_monthly
        PaymentFrequency.Quarterly -> R.string.frequency_quarterly
        PaymentFrequency.HalfYearly -> R.string.frequency_half_yearly
        PaymentFrequency.Yearly -> R.string.frequency_yearly
    }

@get:StringRes
val RenewalReminderTiming.titleRes: Int
    get() = when (this) {
        RenewalReminderTiming.Off -> R.string.reminder_off
        RenewalReminderTiming.PaymentDay -> R.string.reminder_payment_day
        RenewalReminderTiming.OneDayBefore -> R.string.reminder_one_day_before
        RenewalReminderTiming.ThreeDaysBefore -> R.string.reminder_three_days_before
        RenewalReminderTiming.OneWeekBefore -> R.string.reminder_one_week_before
    }

@get:StringRes
val SubscriptionDraftError.messageRes: Int
    get() = when (this) {
        SubscriptionDraftError.NameRequired -> R.string.error_name_required
        SubscriptionDraftError.NameTooLong -> R.string.error_name_too_long
        SubscriptionDraftError.InvalidPrice -> R.string.error_invalid_price
        SubscriptionDraftError.PriceOutOfRange -> R.string.error_price_out_of_range
        SubscriptionDraftError.InvalidEmoji -> R.string.error_invalid_emoji
        SubscriptionDraftError.EndBeforeStart -> R.string.error_end_before_start
    }
