package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.util.UUID

/**
 * One recurring payment the person tracks.
 *
 * Dates are calendar days, not moments in time: a subscription that renews on
 * the 8th renews on the 8th wherever the phone happens to be, so there is no
 * time zone to get wrong.
 */
data class Subscription(
    val id: UUID = UUID.randomUUID(),
    val name: String,
    val frequency: PaymentFrequency,
    val emoji: String,
    /** The amount charged on each payment. Zero is allowed and means "free". */
    val price: Double,
    /** The day of the first payment. Every later payment is counted from here. */
    val startDate: LocalDate,
    val reminderTiming: RenewalReminderTiming = RenewalReminderTiming.PaymentDay,
    val reminderTime: ReminderTime = ReminderTime.Default,
    /**
     * The last day a payment can fall on, for things like a loan that finish.
     * Null means it carries on until it is deleted.
     */
    val endDate: LocalDate? = null,
) {
    companion object {
        const val DEFAULT_EMOJI = "📦"
    }
}

/**
 * How often a subscription charges.
 *
 * [storageKey] is what the database stores, so it must never change even if
 * the names shown on screen do.
 */
enum class PaymentFrequency(val storageKey: String) {
    Weekly("weekly"),
    Fortnightly("fortnightly"),
    Monthly("monthly"),
    Quarterly("quarterly"),
    HalfYearly("halfYearly"),
    Yearly("yearly");

    /**
     * Payments per average year, for the Spending totals. Weekly and
     * fortnightly use 365.25 days so leap years are averaged in; this is
     * separate from [occurrence], which gives real payment dates.
     */
    val annualizationFactor: Double
        get() = when (this) {
            Weekly -> 365.25 / 7
            Fortnightly -> 365.25 / 14
            Monthly -> 12.0
            Quarterly -> 4.0
            HalfYearly -> 2.0
            Yearly -> 1.0
        }

    /**
     * The date of payment number [index] (0 is the start date itself).
     *
     * Always measured from the start date rather than from the previous
     * payment. Stepping from the previous one would drift: 31 Jan, 28 Feb,
     * then 28 Mar instead of 31 Mar.
     */
    fun occurrence(startDate: LocalDate, index: Int): LocalDate {
        val steps = index.toLong()
        return when (this) {
            Weekly -> startDate.plusDays(7 * steps)
            Fortnightly -> startDate.plusDays(14 * steps)
            Monthly -> startDate.plusMonths(steps)
            Quarterly -> startDate.plusMonths(3 * steps)
            HalfYearly -> startDate.plusMonths(6 * steps)
            Yearly -> startDate.plusYears(steps)
        }
    }

    companion object {
        fun fromStorageKey(key: String?): PaymentFrequency =
            entries.firstOrNull { it.storageKey == key } ?: Monthly
    }
}

/** A wall-clock time for a reminder, independent of any particular day. */
data class ReminderTime(val hour: Int, val minute: Int) {
    init {
        require(hour in 0..23) { "Reminder hour must be between 0 and 23." }
        require(minute in 0..59) { "Reminder minute must be between 0 and 59." }
    }

    val minutesAfterMidnight: Int get() = hour * 60 + minute

    companion object {
        val Default = ReminderTime(hour = 9, minute = 0)

        /** Returns null for a value outside one day, so bad stored data can fall back to [Default]. */
        fun fromMinutesAfterMidnight(minutes: Int): ReminderTime? =
            if (minutes in 0 until 24 * 60) ReminderTime(minutes / 60, minutes % 60) else null
    }
}

/**
 * When a renewal reminder arrives relative to the payment.
 *
 * [storageValue] is the number of days before the payment, with -1 for off.
 */
enum class RenewalReminderTiming(val storageValue: Int) {
    Off(-1),
    PaymentDay(0),
    OneDayBefore(1),
    ThreeDaysBefore(3),
    OneWeekBefore(7);

    /** Null when reminders are off for this subscription. */
    val daysBeforePayment: Int? get() = if (this == Off) null else storageValue

    companion object {
        fun fromStorageValue(value: Int?): RenewalReminderTiming =
            entries.firstOrNull { it.storageValue == value } ?: PaymentDay
    }
}
