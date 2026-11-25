package com.lorenzozemp.recur.ui

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lorenzozemp.recur.billing.TipEvent
import com.lorenzozemp.recur.billing.TipJar
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.AppEnvironment
import com.lorenzozemp.recur.data.EnvironmentSource
import com.lorenzozemp.recur.data.PreferencesStore
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.data.SubscriptionRepository
import com.lorenzozemp.recur.data.UserPreferences
import com.lorenzozemp.recur.domain.BillingAnalytics
import com.lorenzozemp.recur.domain.CalendarBilling
import com.lorenzozemp.recur.domain.NameOrdering
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.ReminderTime
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.SubscriptionDraft
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import com.lorenzozemp.recur.reminders.ReminderScheduling
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * The one coordinator behind every screen.
 *
 * Screens read [state] and call the named actions below. They never write to
 * the database or schedule reminders themselves, which keeps the order of
 * those side effects in one place.
 */
class RecurViewModel(
    private val repository: SubscriptionRepository,
    private val preferences: PreferencesStore,
    private val environmentSource: EnvironmentSource,
    private val reminders: ReminderScheduling,
    private val tipJar: TipJar,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** State that belongs to this session rather than to the saved data. */
    private data class Session(
        /** While true the calendar shows this month with today selected, and moves on at midnight. */
        val followsToday: Boolean = true,
        val browsedMonth: YearMonth? = null,
        val browsedSelection: LocalDate? = null,
        val isCalendarMinimized: Boolean = true,
        val sheet: SheetRoute? = null,
        val pendingUndo: Subscription? = null,
        val issue: RecurIssue? = null,
        /** The value the person just asked the reminders switch for, until it settles. */
        val pendingReminderIntent: Boolean? = null,
        val offerSystemSettings: Boolean = false,
        /** A subscription to open once an editor with unsaved changes has closed. */
        val queuedDetailId: UUID? = null,
    )

    private sealed interface SheetRoute {
        data class Detail(val id: UUID) : SheetRoute
        data class Editor(val editor: EditorState) : SheetRoute
    }

    private val session = MutableStateFlow(restoreSession())
    private val feedbackEvents = MutableSharedFlow<RecurFeedback>(extraBufferCapacity = 8)

    /** Haptic moments. Collected at the app root so a closing sheet can't cancel them. */
    val feedback: SharedFlow<RecurFeedback> = feedbackEvents.asSharedFlow()

    private val tipEvents = MutableSharedFlow<TipEvent>(extraBufferCapacity = 4)

    /** A thank-you for each beer, shown once as a snackbar. */
    val tipMessages: SharedFlow<TipEvent> = tipEvents.asSharedFlow()

    // Reminder work runs one at a time, and each turn reads the setting and the
    // subscriptions after it starts. Otherwise a turn that read "off" just
    // before the switch was turned on could run last and cancel the new alarm.
    private val reminderMutex = Mutex()
    private var reminderToggleRevision = 0

    val state: StateFlow<RecurUiState> = combine(
        repository.subscriptions,
        preferences.preferences,
        environmentSource.environment,
        session,
        tipJar.price,
    ) { subscriptions, preferences, environment, session, tipPrice ->
        buildState(subscriptions, preferences, environment, session, tipPrice, isLoaded = true)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        buildState(
            emptyList(), UserPreferences(), environmentSource.environment.value, session.value,
            tipJar.price.value, isLoaded = false,
        ),
    )

    init {
        // Keep the saved copy current, so the open sheet, a half-typed draft and
        // the browsed month survive Android closing the app in the background.
        viewModelScope.launch { session.collect(::saveSession) }
        viewModelScope.launch {
            tipJar.events.collect { event ->
                tipEvents.tryEmit(event)
                if (event == TipEvent.Thanks) feedbackEvents.tryEmit(RecurFeedback.Confirm)
            }
        }
    }

    private fun buildState(
        subscriptions: List<Subscription>,
        preferences: UserPreferences,
        environment: AppEnvironment,
        session: Session,
        tipPrice: String?,
        isLoaded: Boolean,
    ): RecurUiState {
        val names = NameOrdering(environment.locale)
        val today = environment.today
        val month = if (session.followsToday) YearMonth.from(today) else session.browsedMonth ?: YearMonth.from(today)
        val selection = if (session.followsToday) today else session.browsedSelection

        val sheet = when (val route = session.sheet) {
            // A detail sheet whose subscription was deleted elsewhere simply closes.
            is SheetRoute.Detail -> subscriptions.firstOrNull { it.id == route.id }?.let(SheetState::Detail)
            is SheetRoute.Editor -> SheetState.Editor(route.editor)
            null -> null
        }

        return RecurUiState(
            isLoaded = isLoaded,
            environment = environment,
            preferences = preferences,
            subscriptions = subscriptions.sortedWith(preferences.sortOrder.comparator(today, names)),
            billing = BillingAnalytics(today, names).snapshot(subscriptions),
            calendar = CalendarUiState(
                snapshot = CalendarBilling(today, environment.firstDayOfWeek, environment.locale, names)
                    .snapshot(subscriptions, month),
                selectedDate = selection?.takeIf { YearMonth.from(it) == month },
                isMinimized = session.isCalendarMinimized,
            ),
            sheet = sheet,
            pendingUndo = session.pendingUndo,
            issue = session.issue,
            reminders = ReminderUiState(
                isOn = session.pendingReminderIntent ?: preferences.remindersEnabled,
                isChanging = session.pendingReminderIntent != null,
                offerSystemSettings = session.offerSystemSettings,
            ),
            tipPrice = tipPrice,
        )
    }

    // region Lifecycle

    /**
     * Called whenever the app comes to the front: the date may have changed
     * while it was away, notification permission may have been revoked in
     * system settings, and any delivered reminders have now been seen.
     */
    fun onForeground() {
        environmentSource.refresh()
        reminders.clearDelivered()
        tipJar.refresh()
        viewModelScope.launch {
            val stored = preferences.preferences.first()
            if (stored.remindersEnabled && !reminders.canPostReminders()) {
                // The person switched notifications off themselves, so follow
                // quietly: the Settings switch already shows the result.
                preferences.setRemindersEnabled(false)
            }
            reconcileReminders()
        }
    }

    // endregion

    // region Sheets

    fun presentAdd(name: String = "") {
        val draft = SubscriptionDraft(
            name = SubscriptionDraft.sanitizeNameInput(name),
            startDate = state.value.today,
        )
        openSheet(SheetRoute.Editor(EditorState(editingId = null, draft = draft, initialDraft = draft)))
    }

    fun presentDetail(id: UUID) {
        if (state.value.subscription(id) == null) return
        // Never pull an editor with unsaved work out from under the person;
        // remember the request and open it when the editor closes.
        if (hasUnsavedEditor()) {
            session.update { it.copy(queuedDetailId = id) }
        } else {
            openSheet(SheetRoute.Detail(id))
        }
    }

    /**
     * Opens a subscription from a tapped reminder. At a cold start the
     * database hasn't been read yet, so this waits for the first load.
     */
    fun openFromReminder(id: UUID) {
        viewModelScope.launch {
            state.first { it.isLoaded }
            presentDetail(id)
        }
    }

    fun presentEdit(id: UUID) {
        val subscription = state.value.subscription(id) ?: return
        val draft = SubscriptionDraft.from(subscription, state.value.environment.locale)
        openSheet(SheetRoute.Editor(EditorState(editingId = id, draft = draft, initialDraft = draft)))
    }

    fun dismissSheet() {
        session.update { current ->
            val queued = current.queuedDetailId
            current.copy(sheet = queued?.let(SheetRoute::Detail), queuedDetailId = null)
        }
    }

    private fun openSheet(route: SheetRoute) = session.update { it.copy(sheet = route) }

    private fun hasUnsavedEditor(): Boolean =
        (session.value.sheet as? SheetRoute.Editor)?.editor?.hasUnsavedChanges == true

    // endregion

    // region Editor

    fun setDraftName(name: String) = updateDraft { it.copy(name = SubscriptionDraft.sanitizeNameInput(name)) }
    fun setDraftPrice(text: String) = updateDraft { it.copy(priceText = text) }
    fun setDraftStartDate(date: LocalDate) = updateDraft { it.copy(startDate = date) }
    /** Null removes the end date. */
    fun setDraftEndDate(date: LocalDate?) = updateDraft { it.copy(endDate = date) }
    fun setDraftFrequency(frequency: PaymentFrequency) = updateDraft { it.copy(frequency = frequency) }
    fun setDraftEmoji(emoji: String) = updateDraft { it.copy(emoji = emoji) }
    fun setDraftReminderTiming(timing: RenewalReminderTiming) = updateDraft { it.copy(reminderTiming = timing) }
    fun setDraftReminderTime(time: ReminderTime) = updateDraft { it.copy(reminderTime = time) }

    private fun updateDraft(change: (SubscriptionDraft) -> SubscriptionDraft) = updateEditor {
        it.copy(draft = change(it.draft))
    }

    private fun updateEditor(change: (EditorState) -> EditorState) = session.update { current ->
        val route = current.sheet as? SheetRoute.Editor ?: return@update current
        current.copy(sheet = SheetRoute.Editor(change(route.editor)))
    }

    /** Validates the open editor and saves it. Invalid input stays on screen with its errors shown. */
    fun saveEditor(onSaved: () -> Unit = {}) {
        val editor = (session.value.sheet as? SheetRoute.Editor)?.editor ?: return
        if (editor.isSaving) return
        val validated = editor.draft.validated(state.value.environment.locale, state.value.money.maxPrice)
        if (validated == null) {
            updateEditor { it.copy(showErrors = true) }
            feedbackEvents.tryEmit(RecurFeedback.Reject)
            return
        }
        val subscription = Subscription(
            id = editor.editingId ?: UUID.randomUUID(),
            name = validated.name,
            frequency = validated.frequency,
            emoji = validated.emoji,
            price = validated.price,
            startDate = validated.startDate,
            reminderTiming = validated.reminderTiming,
            reminderTime = validated.reminderTime,
            endDate = validated.endDate,
        )
        updateEditor { it.copy(isSaving = true) }
        viewModelScope.launch {
            // Save first. A reminder is an optional companion to the saved
            // subscription, so a reminder problem must never undo the save.
            val saved = runCatching { repository.save(subscription) }.isSuccess
            if (!saved) {
                updateEditor { it.copy(isSaving = false) }
                reportIssue(RecurIssue.SaveFailed)
                return@launch
            }
            onSaved()
            // The draft is saved, so nothing is lost by closing over it.
            session.update { it.copy(sheet = it.queuedDetailId?.let(SheetRoute::Detail), queuedDetailId = null) }
            feedbackEvents.tryEmit(RecurFeedback.Confirm)
            reconcileReminders()
        }
    }

    // endregion

    // region Delete and undo

    /** Deletes straight away and offers Undo, rather than asking first. */
    fun delete(id: UUID) {
        val subscription = state.value.subscription(id) ?: return
        viewModelScope.launch {
            if (runCatching { repository.delete(id) }.isFailure) {
                reportIssue(RecurIssue.DeleteFailed)
                return@launch
            }
            session.update { it.copy(sheet = null, queuedDetailId = null, pendingUndo = subscription) }
            feedbackEvents.tryEmit(RecurFeedback.Confirm)
            reconcileReminders()
        }
    }

    /** Puts the deleted subscription back exactly as it was, with the same id. */
    fun undoDelete() {
        val subscription = session.value.pendingUndo ?: return
        session.update { it.copy(pendingUndo = null) }
        viewModelScope.launch {
            if (runCatching { repository.save(subscription) }.isFailure) {
                reportIssue(RecurIssue.SaveFailed)
                return@launch
            }
            reconcileReminders()
        }
    }

    /** The snackbar timed out or was swiped away; the delete now stands. */
    fun undoExpired() = session.update { it.copy(pendingUndo = null) }

    // endregion

    // region Calendar

    /** Browses to another month. Nothing saved changes; this is only what the calendar shows. */
    fun moveCalendarMonth(by: Int) {
        if (by == 0) return
        val month = state.value.calendar.snapshot.month.plusMonths(by.toLong())
        session.update { it.copy(followsToday = false, browsedMonth = month, browsedSelection = null) }
    }

    /** Selects a day of the displayed month. Selecting today resumes following the date. */
    fun selectCalendarDate(date: LocalDate) {
        val calendar = state.value.calendar
        if (YearMonth.from(date) != calendar.snapshot.month) return
        session.update {
            if (date == state.value.today) {
                it.copy(followsToday = true, browsedMonth = null, browsedSelection = null)
            } else {
                it.copy(followsToday = false, browsedMonth = calendar.snapshot.month, browsedSelection = date)
            }
        }
    }

    /** Minimising only changes what the card shows; the selected day is kept for when it expands. */
    fun setCalendarMinimized(isMinimized: Boolean) = session.update { it.copy(isCalendarMinimized = isMinimized) }

    fun showCalendarToday() = session.update {
        it.copy(followsToday = true, browsedMonth = null, browsedSelection = null)
    }

    // endregion

    // region Settings

    fun setSortOrder(order: SubscriptionSortOrder) {
        viewModelScope.launch { preferences.setSortOrder(order) }
    }

    fun setAppearance(appearance: AppAppearance) {
        viewModelScope.launch { preferences.setAppearance(appearance) }
    }

    fun setUseWallpaperColors(enabled: Boolean) {
        viewModelScope.launch { preferences.setUseWallpaperColors(enabled) }
    }

    fun setToolbarSide(side: ToolbarSide) {
        viewModelScope.launch { preferences.setToolbarSide(side) }
    }

    /** Null goes back to "Auto". Amounts are relabelled, never converted. */
    fun setCurrencyCode(code: String?) {
        viewModelScope.launch { preferences.setCurrencyCode(code) }
    }

    /**
     * Applies the reminders switch. [permissionGranted] is the result of the
     * notification permission request the screen made before calling this,
     * and [canAskAgain] is false once Android will no longer show its prompt.
     *
     * The stored setting only flips once scheduling has worked, so the switch
     * shows the requested value in the meantime instead of snapping back.
     */
    fun setRemindersEnabled(enabled: Boolean, permissionGranted: Boolean = true, canAskAgain: Boolean = true) {
        val revision = ++reminderToggleRevision
        session.update { it.copy(pendingReminderIntent = enabled, offerSystemSettings = false) }
        viewModelScope.launch {
            val allowed = !enabled || (permissionGranted && reminders.canPostReminders())
            val result = runCatching {
                reminderMutex.withLock {
                    reminders.reconcile(repository.all(), enabled && allowed)
                    // Stored in the same turn as the alarm, so the two always agree.
                    preferences.setRemindersEnabled(enabled && allowed)
                }
            }
            // A newer tap on the switch owns the outcome now.
            if (revision != reminderToggleRevision) return@launch
            when {
                result.isFailure -> reportIssue(RecurIssue.ReminderFailed)
                // Only system settings can fix a refusal Android won't ask about
                // again, or a channel muted while the permission is granted.
                enabled && !allowed -> session.update { it.copy(offerSystemSettings = !canAskAgain || permissionGranted) }
            }
            session.update { it.copy(pendingReminderIntent = null) }
        }
    }

    fun dismissSystemSettingsOffer() = session.update { it.copy(offerSystemSettings = false) }

    /** Google Play's sheet needs the screen to open over; the result arrives through the tip jar. */
    fun buyBeer(activity: Activity) = tipJar.buy(activity)

    // endregion

    fun dismissIssue() = session.update { it.copy(issue = null) }

    private fun reportIssue(issue: RecurIssue) {
        session.update { it.copy(issue = issue) }
        feedbackEvents.tryEmit(RecurFeedback.Reject)
    }

    private suspend fun reconcileReminders() {
        runCatching {
            reminderMutex.withLock {
                val enabled = preferences.preferences.first().remindersEnabled
                reminders.reconcile(repository.all(), enabled && reminders.canPostReminders())
            }
        }.onFailure { reportIssue(RecurIssue.ReminderFailed) }
    }

    // region Saved state

    private fun saveSession(session: Session) {
        savedState[KEY_FOLLOWS_TODAY] = session.followsToday
        savedState[KEY_MONTH] = session.browsedMonth?.toString()
        savedState[KEY_SELECTION] = session.browsedSelection?.toEpochDay()
        savedState[KEY_MINIMIZED] = session.isCalendarMinimized
        when (val sheet = session.sheet) {
            is SheetRoute.Detail -> {
                savedState[KEY_SHEET] = SHEET_DETAIL
                savedState[KEY_SHEET_ID] = sheet.id.toString()
            }
            is SheetRoute.Editor -> {
                savedState[KEY_SHEET] = SHEET_EDITOR
                savedState[KEY_SHEET_ID] = sheet.editor.editingId?.toString()
                savedState[KEY_DRAFT] = sheet.editor.draft.toSavedList()
                savedState[KEY_INITIAL_DRAFT] = sheet.editor.initialDraft.toSavedList()
                savedState[KEY_SHOW_ERRORS] = sheet.editor.showErrors
            }
            null -> savedState[KEY_SHEET] = null
        }
    }

    private fun restoreSession(): Session {
        val sheetId = savedState.get<String>(KEY_SHEET_ID)?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        val sheet = when (savedState.get<String>(KEY_SHEET)) {
            SHEET_DETAIL -> sheetId?.let(SheetRoute::Detail)
            SHEET_EDITOR -> {
                val draft = savedState.get<ArrayList<String>>(KEY_DRAFT)?.toDraft()
                val initial = savedState.get<ArrayList<String>>(KEY_INITIAL_DRAFT)?.toDraft()
                if (draft != null && initial != null) {
                    SheetRoute.Editor(
                        EditorState(sheetId, draft, initial, showErrors = savedState[KEY_SHOW_ERRORS] ?: false)
                    )
                } else null
            }
            else -> null
        }
        return Session(
            followsToday = savedState[KEY_FOLLOWS_TODAY] ?: true,
            browsedMonth = savedState.get<String>(KEY_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
            browsedSelection = savedState.get<Long>(KEY_SELECTION)?.let(LocalDate::ofEpochDay),
            isCalendarMinimized = savedState[KEY_MINIMIZED] ?: true,
            sheet = sheet,
        )
    }

    // A draft is saved as plain strings because that is what Android can keep
    // across process death without extra plumbing.
    private fun SubscriptionDraft.toSavedList() = arrayListOf(
        name, priceText, startDate.toEpochDay().toString(), frequency.storageKey, emoji,
        reminderTiming.storageValue.toString(), reminderTime.minutesAfterMidnight.toString(),
        // Empty stands for "no end date".
        endDate?.toEpochDay()?.toString().orEmpty(),
    )

    private fun List<String>.toDraft(): SubscriptionDraft? = runCatching {
        SubscriptionDraft(
            name = this[0],
            priceText = this[1],
            startDate = LocalDate.ofEpochDay(this[2].toLong()),
            frequency = PaymentFrequency.fromStorageKey(this[3]),
            emoji = this[4],
            reminderTiming = RenewalReminderTiming.fromStorageValue(this[5].toInt()),
            reminderTime = ReminderTime.fromMinutesAfterMidnight(this[6].toInt()) ?: ReminderTime.Default,
            endDate = getOrNull(7)?.toLongOrNull()?.let(LocalDate::ofEpochDay),
        )
    }.getOrNull()

    // endregion

    private companion object {
        const val KEY_FOLLOWS_TODAY = "calendar.followsToday"
        const val KEY_MONTH = "calendar.month"
        const val KEY_SELECTION = "calendar.selection"
        const val KEY_MINIMIZED = "calendar.minimized"
        const val KEY_SHEET = "sheet.kind"
        const val KEY_SHEET_ID = "sheet.id"
        const val KEY_DRAFT = "sheet.draft"
        const val KEY_INITIAL_DRAFT = "sheet.initialDraft"
        const val KEY_SHOW_ERRORS = "sheet.showErrors"
        const val SHEET_DETAIL = "detail"
        const val SHEET_EDITOR = "editor"
    }
}
