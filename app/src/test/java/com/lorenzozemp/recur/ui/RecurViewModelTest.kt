package com.lorenzozemp.recur.ui

import androidx.lifecycle.SavedStateHandle
import com.lorenzozemp.recur.billing.TipEvent
import com.lorenzozemp.recur.data.UserPreferences
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.SubscriptionDraftError
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import com.lorenzozemp.recur.domain.date
import com.lorenzozemp.recur.domain.testSubscription
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

/** The coordinator's actions: saving, deleting, undo, the calendar and reminders. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecurViewModelTest {
    private val today = date(2026, 8, 2)
    private val repository = FakeRepository()
    private val preferences = FakePreferences()
    private val environment = FakeEnvironment(today)
    private val reminders = RecordingReminders()
    private val tipJar = FakeTipJar()
    private val savedState = SavedStateHandle()

    // Unconfined runs each launched step immediately, so a test reads state
    // straight after calling an action.
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle = savedState) =
        RecurViewModel(repository, preferences, environment, reminders, tipJar, handle)

    private fun RecurViewModel.editor() = (state.value.sheet as SheetState.Editor).editor

    private fun RecurViewModel.addValid(name: String = "Netflix", price: String = "22.99") {
        presentAdd()
        setDraftName(name)
        setDraftPrice(price)
        saveEditor()
    }

    // --- Saving ---

    @Test fun addingSavesClosesTheSheetAndConfirms() = runTest {
        val viewModel = viewModel()
        val feedback = mutableListOf<RecurFeedback>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.feedback.collect(feedback::add) }

        viewModel.addValid()

        val saved = repository.subscriptions.value.single()
        assertEquals("Netflix", saved.name)
        assertEquals(22.99, saved.price, 0.0)
        assertEquals(today, saved.startDate)
        assertNull(viewModel.state.value.sheet)
        assertEquals(listOf(RecurFeedback.Confirm), feedback)
        assertEquals(listOf("Netflix"), viewModel.state.value.subscriptions.map { it.name })
    }

    @Test fun anInvalidDraftStaysOpenWithItsErrorsAndSavesNothing() = runTest {
        val viewModel = viewModel()
        val feedback = mutableListOf<RecurFeedback>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.feedback.collect(feedback::add) }

        viewModel.presentAdd()
        assertFalse(viewModel.editor().showErrors)
        viewModel.saveEditor()

        assertTrue(viewModel.editor().showErrors)
        val validation = viewModel.editor().draft.validation(viewModel.state.value.environment.locale)
        assertEquals(SubscriptionDraftError.NameRequired, validation.nameError)
        assertEquals(SubscriptionDraftError.InvalidPrice, validation.priceError)
        assertTrue(repository.subscriptions.value.isEmpty())
        assertEquals(listOf(RecurFeedback.Reject), feedback)
    }

    @Test fun aPriceOverTheDollarLimitSavesOnceTheCurrencyAllowsIt() = runTest {
        val viewModel = viewModel()

        viewModel.addValid(name = "Streaming", price = "17000")
        assertEquals(SubscriptionDraftError.PriceOutOfRange, viewModel.editor().draft.validation(
            viewModel.state.value.environment.locale, viewModel.state.value.money.maxPrice,
        ).priceError)
        assertTrue(repository.subscriptions.value.isEmpty())

        viewModel.setCurrencyCode("KRW")
        viewModel.saveEditor()

        assertEquals(17_000.0, repository.subscriptions.value.single().price, 0.0)
    }

    @Test fun aFailedSaveKeepsTheDraftAndReportsTheProblem() = runTest {
        val viewModel = viewModel()
        repository.failNextWrite = true
        var savedCallbackCount = 0

        viewModel.presentAdd()
        viewModel.setDraftName("Netflix")
        viewModel.setDraftPrice("22.99")
        viewModel.saveEditor(onSaved = { savedCallbackCount++ })

        assertEquals(0, savedCallbackCount)
        assertEquals(RecurIssue.SaveFailed, viewModel.state.value.issue)
        assertEquals("Netflix", viewModel.editor().draft.name)
        assertFalse(viewModel.editor().isSaving)
        assertTrue(reminders.calls.isEmpty())
    }

    @Test fun editingKeepsTheIdentifierAndChangesTheValues() = runTest {
        val original = testSubscription(name = "Gym", price = 18.5, startDate = date(2026, 7, 3))
        repository.subscriptions.value = listOf(original)
        val viewModel = viewModel()

        viewModel.presentEdit(original.id)
        assertEquals("18.5", viewModel.editor().draft.priceText)
        assertFalse(viewModel.editor().hasUnsavedChanges)
        viewModel.setDraftPrice("20")
        viewModel.setDraftFrequency(PaymentFrequency.Weekly)
        assertTrue(viewModel.editor().hasUnsavedChanges)
        viewModel.saveEditor()

        val saved = repository.subscriptions.value.single()
        assertEquals(original.id, saved.id)
        assertEquals(20.0, saved.price, 0.0)
        assertEquals(PaymentFrequency.Weekly, saved.frequency)
        assertEquals(original.startDate, saved.startDate)
    }

    @Test fun pastedNamesAreTrimmedToOneLineAsTheyAreTyped() = runTest {
        val viewModel = viewModel()
        viewModel.presentAdd()
        viewModel.setDraftName("Streaming\nService")
        assertEquals("Streaming Service", viewModel.editor().draft.name)
    }

    // --- Delete and undo ---

    @Test fun deleteRemovesAtOnceAndUndoRestoresTheSameRecord() = runTest {
        val subscription = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
        repository.subscriptions.value = listOf(subscription)
        val viewModel = viewModel()
        viewModel.presentDetail(subscription.id)

        viewModel.delete(subscription.id)

        assertTrue(repository.subscriptions.value.isEmpty())
        assertNull(viewModel.state.value.sheet)
        assertEquals(subscription, viewModel.state.value.pendingUndo)

        viewModel.undoDelete()

        assertEquals(listOf(subscription), repository.subscriptions.value)
        assertNull(viewModel.state.value.pendingUndo)
    }

    @Test fun onceUndoExpiresTheDeleteStands() = runTest {
        val subscription = testSubscription(startDate = date(2025, 3, 8))
        repository.subscriptions.value = listOf(subscription)
        val viewModel = viewModel()

        viewModel.delete(subscription.id)
        viewModel.undoExpired()
        viewModel.undoDelete()

        assertTrue(repository.subscriptions.value.isEmpty())
    }

    // --- Derived state ---

    @Test fun changingTheSortOrderReordersTheList() = runTest {
        repository.subscriptions.value = listOf(
            testSubscription(name = "Alpha", price = 5.0, startDate = date(2026, 1, 20)),
            testSubscription(name = "Bravo", price = 50.0, startDate = date(2026, 1, 5)),
        )
        val viewModel = viewModel()
        assertEquals(listOf("Bravo", "Alpha"), viewModel.state.value.subscriptions.map { it.name })

        viewModel.setSortOrder(SubscriptionSortOrder.NameAscending)
        assertEquals(listOf("Alpha", "Bravo"), viewModel.state.value.subscriptions.map { it.name })
    }

    @Test fun homeSpendingAndCalendarAreBuiltFromTheSameList() = runTest {
        repository.subscriptions.value = listOf(testSubscription(price = 10.0, startDate = date(2026, 7, 20)))
        val state = viewModel().state.value

        assertTrue(state.isLoaded)
        assertEquals(10.0, state.billing.remainingMonth.total, 0.0)
        assertEquals(120.0, state.billing.annualizedSpend, 0.0)
        assertEquals(1, state.calendar.snapshot.paymentCount)
    }

    // --- Calendar ---

    @Test fun theCalendarOpensMinimisedOnThisMonthWithTodaySelected() = runTest {
        val calendar = viewModel().state.value.calendar
        assertTrue(calendar.isMinimized)
        assertEquals(YearMonth.of(2026, 8), calendar.snapshot.month)
        assertEquals(today, calendar.selectedDate)
    }

    @Test fun browsingClearsTheSelectionAndTodayBringsItBack() = runTest {
        val viewModel = viewModel()

        viewModel.moveCalendarMonth(by = 1)
        assertEquals(YearMonth.of(2026, 9), viewModel.state.value.calendar.snapshot.month)
        assertNull(viewModel.state.value.calendar.selectedDate)

        viewModel.selectCalendarDate(date(2026, 9, 14))
        assertEquals(date(2026, 9, 14), viewModel.state.value.calendar.selectedDate)

        // A day from another month is one of the dimmed cells and can't be selected.
        viewModel.selectCalendarDate(date(2026, 10, 1))
        assertEquals(date(2026, 9, 14), viewModel.state.value.calendar.selectedDate)

        viewModel.showCalendarToday()
        assertEquals(YearMonth.of(2026, 8), viewModel.state.value.calendar.snapshot.month)
        assertEquals(today, viewModel.state.value.calendar.selectedDate)
    }

    @Test fun minimisingKeepsTheSelectedDay() = runTest {
        val viewModel = viewModel()
        viewModel.selectCalendarDate(date(2026, 8, 20))

        viewModel.setCalendarMinimized(false)
        viewModel.setCalendarMinimized(true)

        assertEquals(date(2026, 8, 20), viewModel.state.value.calendar.selectedDate)
    }

    @Test fun atMidnightTheCalendarFollowsTodayAndPaymentsBecomePaid() = runTest {
        repository.subscriptions.value = listOf(testSubscription(startDate = date(2026, 8, 3)))
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.calendar.snapshot.paymentDays.single().payments.single().isPaid)

        environment.setToday(date(2026, 8, 3))

        assertEquals(date(2026, 8, 3), viewModel.state.value.calendar.selectedDate)
        assertTrue(viewModel.state.value.calendar.snapshot.paymentDays.single().payments.single().isPaid)
    }

    @Test fun aNewDayDoesNotMoveSomeoneBrowsingAnotherMonth() = runTest {
        val viewModel = viewModel()
        viewModel.moveCalendarMonth(by = -3)
        viewModel.selectCalendarDate(date(2026, 5, 9))

        environment.setToday(date(2026, 9, 1))

        assertEquals(YearMonth.of(2026, 5), viewModel.state.value.calendar.snapshot.month)
        assertEquals(date(2026, 5, 9), viewModel.state.value.calendar.selectedDate)
    }

    // --- Saved state ---

    @Test fun aHalfTypedDraftAndTheBrowsedMonthSurviveTheAppBeingClosedInTheBackground() = runTest {
        val first = viewModel()
        first.moveCalendarMonth(by = 2)
        first.setCalendarMinimized(false)
        first.presentAdd()
        first.setDraftName("Half typ")
        first.setDraftPrice("4.")

        // A new view model handed the same saved state is what Android does
        // when it brings the app back after reclaiming its memory.
        val restored = viewModel(savedState)

        assertEquals("Half typ", restored.editor().draft.name)
        assertEquals("4.", restored.editor().draft.priceText)
        assertTrue(restored.editor().hasUnsavedChanges)
        assertEquals(YearMonth.of(2026, 10), restored.state.value.calendar.snapshot.month)
        assertFalse(restored.state.value.calendar.isMinimized)
    }

    // --- Opening from outside ---

    @Test fun aReminderTapWaitsForAnEditorWithUnsavedChanges() = runTest {
        val subscription = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
        repository.subscriptions.value = listOf(subscription)
        val viewModel = viewModel()
        viewModel.presentAdd()
        viewModel.setDraftName("Unsaved")

        viewModel.presentDetail(subscription.id)
        assertEquals("Unsaved", viewModel.editor().draft.name)

        viewModel.dismissSheet()
        assertEquals(subscription, (viewModel.state.value.sheet as SheetState.Detail).subscription)
    }

    // --- Reminders ---

    @Test fun everyChangeReconcilesRemindersWithTheStoredSetting() = runTest {
        preferences.preferences.value = UserPreferences(remindersEnabled = true)
        val viewModel = viewModel()

        viewModel.addValid("Netflix")
        val id = repository.subscriptions.value.single().id
        viewModel.delete(id)
        viewModel.undoDelete()

        assertEquals(
            listOf(
                RecordingReminders.Call(listOf("Netflix"), true),
                RecordingReminders.Call(emptyList(), true),
                RecordingReminders.Call(listOf("Netflix"), true),
            ),
            reminders.calls,
        )
    }

    @Test fun turningRemindersOnStoresTheSettingOnlyAfterSchedulingWorks() = runTest {
        val viewModel = viewModel()

        viewModel.setRemindersEnabled(true)

        assertTrue(preferences.preferences.value.remindersEnabled)
        assertTrue(viewModel.state.value.reminders.isOn)
        assertFalse(viewModel.state.value.reminders.isChanging)
        assertEquals(RecordingReminders.Call(emptyList(), true), reminders.calls.last())
    }

    @Test fun turningRemindersOnAsTheAppReturnsToTheFrontLeavesTheAlarmSet() = runTest {
        // Android's permission prompt closes and the app comes back to the front
        // in the same moment, so the switch and the "back in front" check overlap.
        // Holding each database read back lets the two interleave as they do on a phone.
        val heldReads = mutableListOf<CompletableDeferred<Unit>>()
        repository.beforeRead = { CompletableDeferred<Unit>().also { heldReads += it }.await() }
        val viewModel = viewModel()

        viewModel.setRemindersEnabled(true)
        viewModel.onForeground()
        repository.beforeRead = null
        heldReads.toList().forEach { it.complete(Unit) }

        assertTrue(preferences.preferences.value.remindersEnabled)
        assertTrue(reminders.calls.last().enabled)
    }

    @Test fun aRefusedPermissionSettlesTheSwitchBackToOff() = runTest {
        val viewModel = viewModel()

        viewModel.setRemindersEnabled(true, permissionGranted = false, canAskAgain = true)

        assertFalse(preferences.preferences.value.remindersEnabled)
        assertFalse(viewModel.state.value.reminders.isOn)
        assertFalse(viewModel.state.value.reminders.offerSystemSettings)
    }

    @Test fun anEarlierPermanentRefusalOffersSystemSettings() = runTest {
        val viewModel = viewModel()

        viewModel.setRemindersEnabled(true, permissionGranted = false, canAskAgain = false)

        assertTrue(viewModel.state.value.reminders.offerSystemSettings)
        viewModel.dismissSystemSettingsOffer()
        assertFalse(viewModel.state.value.reminders.offerSystemSettings)
    }

    @Test fun aMutedChannelWithPermissionGrantedAlsoOffersSystemSettings() = runTest {
        val viewModel = viewModel()
        reminders.permitted = false

        viewModel.setRemindersEnabled(true, permissionGranted = true)

        assertFalse(preferences.preferences.value.remindersEnabled)
        assertTrue(viewModel.state.value.reminders.offerSystemSettings)
    }

    @Test fun aReminderTappedAtAColdStartOpensOnceTheDataHasLoaded() = runTest {
        val subscription = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
        repository.subscriptions.value = listOf(subscription)
        val viewModel = viewModel()

        viewModel.openFromReminder(subscription.id)

        assertEquals(subscription, (viewModel.state.value.sheet as SheetState.Detail).subscription)
    }

    @Test fun aSchedulingFailureLeavesTheSettingOffAndReportsIt() = runTest {
        val viewModel = viewModel()
        reminders.failNext = true

        viewModel.setRemindersEnabled(true)

        assertFalse(preferences.preferences.value.remindersEnabled)
        assertEquals(RecurIssue.ReminderFailed, viewModel.state.value.issue)
    }

    @Test fun permissionRevokedInSystemSettingsTurnsRemindersOffQuietly() = runTest {
        preferences.preferences.value = UserPreferences(remindersEnabled = true)
        val viewModel = viewModel()
        reminders.permitted = false

        viewModel.onForeground()

        assertFalse(preferences.preferences.value.remindersEnabled)
        assertNull(viewModel.state.value.issue)
        assertEquals(1, reminders.clearedDelivered)
        assertEquals(1, environment.refreshCount)
        assertEquals(RecordingReminders.Call(emptyList(), false), reminders.calls.last())
    }

    // --- Tip jar ---

    @Test fun theBeerRowAppearsOnlyOnceGooglePlayHasAPrice() = runTest {
        val viewModel = viewModel()
        assertNull(viewModel.state.value.tipPrice)

        tipJar.price.value = "$4.99"

        assertEquals("$4.99", viewModel.state.value.tipPrice)
    }

    @Test fun aBoughtBeerIsThankedOnceWithAHaptic() = runTest {
        val viewModel = viewModel()
        val messages = mutableListOf<TipEvent>()
        val feedback = mutableListOf<RecurFeedback>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.tipMessages.collect(messages::add) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.feedback.collect(feedback::add) }

        tipJar.events.emit(TipEvent.Pending)
        tipJar.events.emit(TipEvent.Thanks)

        assertEquals(listOf(TipEvent.Pending, TipEvent.Thanks), messages)
        // Only a finished payment earns the haptic; a pending one hasn't been paid yet.
        assertEquals(listOf(RecurFeedback.Confirm), feedback)
    }

    @Test fun comingBackToTheAppChecksForBeersThatClearedWhileAway() = runTest {
        val viewModel = viewModel()

        viewModel.onForeground()

        // Unfinished purchases are refunded after three days, so each return looks for them.
        assertEquals(1, tipJar.refreshCount)
    }
}
