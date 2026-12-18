package com.lorenzozemp.recur.ui

import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.AppEnvironment
import com.lorenzozemp.recur.data.UserPreferences
import com.lorenzozemp.recur.domain.BillingSnapshot
import com.lorenzozemp.recur.domain.CalendarDay
import com.lorenzozemp.recur.domain.CalendarMonthSnapshot
import com.lorenzozemp.recur.domain.MoneyFormatter
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.SubscriptionDraft
import com.lorenzozemp.recur.domain.hasEnded
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ThemeUiState(
    val isLoaded: Boolean,
    val appearance: AppAppearance,
    val useWallpaperColors: Boolean,
)

/**
 * Everything the screens draw, built in one place from one list of
 * subscriptions so Home, Spending and Calendar always agree.
 */
data class RecurUiState(
    /** False until the first read from the database arrives, so launch doesn't flash the empty state. */
    val isLoaded: Boolean,
    val environment: AppEnvironment,
    val preferences: UserPreferences,
    /** In the order chosen in Settings. */
    val subscriptions: List<Subscription>,
    val billing: BillingSnapshot,
    val calendar: CalendarUiState,
    val sheet: SheetState?,
    /** The subscription just deleted, while the Undo snackbar is showing. */
    val pendingUndo: Subscription?,
    val issue: RecurIssue?,
    val reminders: ReminderUiState,
    /** Google Play's price for a beer, or null when one can't be bought, which hides the row. */
    val tipPrice: String? = null,
    val money: MoneyFormatter = MoneyFormatter.forLocaleAndCode(environment.locale, preferences.currencyCode),
    /** Home lists these two apart: what is still being paid, then what has finished. */
    val activeSubscriptions: List<Subscription> = subscriptions.filterNot { it.hasEnded(environment.today) },
    val endedSubscriptions: List<Subscription> = subscriptions.filter { it.hasEnded(environment.today) },
    val nextPaymentById: Map<UUID, LocalDate?> = emptyMap(),
    val subscriptionsById: Map<UUID, Subscription> = subscriptions.associateBy { it.id },
) {
    val today: LocalDate get() = environment.today

    /** Nothing has been added. False while still loading, so launch doesn't flash the empty state. */
    val isEmpty: Boolean get() = isLoaded && subscriptions.isEmpty()

    fun subscription(id: UUID): Subscription? = subscriptionsById[id]
}

data class CalendarUiState(
    val snapshot: CalendarMonthSnapshot,
    /** Null after browsing to another month, until a day is tapped. */
    val selectedDate: LocalDate?,
    /** True shows the dot overview and the whole month's payments. */
    val isMinimized: Boolean,
) {
    val selectedDay: CalendarDay?
        get() = selectedDate?.let { date ->
            val days = snapshot.days
            if (days.isEmpty()) return@let null
            val offset = ChronoUnit.DAYS.between(days.first().date, date)
            if (offset < 0L || offset >= days.size) return@let null
            days[offset.toInt()].takeIf { it.isInDisplayedMonth && it.date == date }
        }
}

/** What the reminders switch in Settings shows. */
data class ReminderUiState(
    /** The requested value while a change is in flight, the stored value once it settles. */
    val isOn: Boolean = false,
    val isChanging: Boolean = false,
    /** True after a refusal Android won't ask about again; Settings then offers a link to system settings. */
    val offerSystemSettings: Boolean = false,
)

/** The sheet currently open over the tabs. Only one can be open at a time. */
sealed interface SheetState {
    data class Detail(val subscription: Subscription) : SheetState
    data class Editor(val editor: EditorState) : SheetState
}

data class EditorState(
    /** Null while adding a new subscription. */
    val editingId: UUID?,
    val draft: SubscriptionDraft,
    /** The draft as the sheet opened, to tell whether anything has changed. */
    val initialDraft: SubscriptionDraft,
    /** Errors stay hidden until the first Save, so an empty new form isn't covered in red. */
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
) {
    val isNew: Boolean get() = editingId == null
    val hasUnsavedChanges: Boolean get() = draft != initialDraft
}

/** A problem worth telling the person about. */
enum class RecurIssue { SaveFailed, DeleteFailed, ReminderFailed }

/** A moment that deserves a haptic. Sent once, never replayed. */
enum class RecurFeedback { Confirm, Reject }
