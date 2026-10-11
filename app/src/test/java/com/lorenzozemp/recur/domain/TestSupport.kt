package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.util.Locale
import java.util.UUID

fun date(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day)

val australia: Locale = Locale.forLanguageTag("en-AU")

/** A subscription with sensible defaults; tests set only what they are about. */
fun testSubscription(
    id: UUID = UUID.randomUUID(),
    name: String = "Service",
    frequency: PaymentFrequency = PaymentFrequency.Monthly,
    emoji: String = "📦",
    price: Double = 10.0,
    startDate: LocalDate,
    reminderTiming: RenewalReminderTiming = RenewalReminderTiming.PaymentDay,
    reminderTime: ReminderTime = ReminderTime.Default,
    endDate: LocalDate? = null,
) = Subscription(id, name, frequency, emoji, price, startDate, reminderTiming, reminderTime, endDate)
