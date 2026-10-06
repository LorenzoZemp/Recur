package com.lorenzozemp.recur.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.date
import com.lorenzozemp.recur.domain.testSubscription
import com.lorenzozemp.recur.ui.theme.RecurTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end flows through the real UI, against fakes with a fixed date and
 * region so they never touch saved data and always see the same day.
 */
@RunWith(AndroidJUnit4::class)
class RecurAppTest {
    @get:Rule val compose = createComposeRule()

    private val today = date(2026, 10, 6)
    private val repository = FakeRepository()
    private val reminders = RecordingReminders()

    private fun launch(vararg subscriptions: Subscription) {
        repository.subscriptions.value = subscriptions.toList()
        val viewModel = RecurViewModel(repository, FakePreferences(), FakeEnvironment(today), reminders, SavedStateHandle())
        compose.setContent { RecurTheme { RecurApp(viewModel) } }
    }

    private fun stateDescriptionContains(text: String) = SemanticsMatcher("state description contains '$text'") {
        it.config.getOrNull(SemanticsProperties.StateDescription)?.contains(text) == true
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasContentDescription(label))
    private fun row(name: String) = compose.onNode(hasContentDescription(name) and stateDescriptionContains("next payment"))
    private fun hero() = compose.onNodeWithContentDescription("Due by 31 October")

    @Test fun aSubscriptionCanBeAddedOpenedAndEdited() {
        launch()
        compose.onNodeWithText("Add a subscription to start tracking recurring payments.").assertIsDisplayed()
        hero().assert(stateDescriptionContains("$0.00"))

        compose.onNode(hasContentDescription("Add subscription")).performClick()
        field("Name").performTextInput("Netflix")
        field("Price (AUD)").performTextInput("22.99")
        compose.onNodeWithText("Your next payment will be 6 November 2026.").assertExists()
        compose.onNodeWithText("Save").performClick()

        // A subscription that starts today is due today, so the month's total includes it.
        row("Netflix").assert(stateDescriptionContains("Monthly, next payment 6 November 2026, $22.99"))
        hero().assert(stateDescriptionContains("$22.99, 1 scheduled payment across 1 subscription"))

        row("Netflix").performClick()
        compose.onNodeWithText("Paid so far").assertIsDisplayed()
        compose.onNodeWithText("Edit").performClick()
        field("Price (AUD)").performTextReplacement("25")
        compose.onNodeWithText("Save").performClick()

        row("Netflix").assert(stateDescriptionContains("$25.00"))
        assertEquals(25.0, repository.subscriptions.value.single().price, 0.0)
    }

    @Test fun savingAnEmptyFormShowsWhatIsMissingAndSavesNothing() {
        launch()
        compose.onNode(hasContentDescription("Add subscription")).performClick()
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Enter a subscription name.").assertExists()
        compose.onNodeWithText("Enter a valid price using your region’s decimal separator.").assertExists()
        assertTrue(repository.subscriptions.value.isEmpty())
    }

    @Test fun closingAChangedDraftAsksFirst() {
        launch()
        compose.onNode(hasContentDescription("Add subscription")).performClick()
        field("Name").performTextInput("Half typed")

        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Discard changes?").assertIsDisplayed()
        compose.onNodeWithText("Keep editing").performClick()
        field("Name").assert(hasText("Half typed"))

        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Discard").performClick()
        compose.onNodeWithText("Save").assertDoesNotExist()
    }

    @Test fun swipingLeftDeletesAndUndoBringsItBack() {
        val spotify = testSubscription(name = "Spotify", price = 13.99, startDate = date(2025, 3, 8))
        launch(spotify, testSubscription(name = "Gym", price = 18.5, startDate = date(2026, 8, 3)))
        // Spotify renews on the 8th; the gym's next monthly payment is in November.
        hero().assert(stateDescriptionContains("$13.99, 1 scheduled payment across 1 subscription"))

        row("Spotify").performTouchInput { swipeLeft() }

        row("Spotify").assertDoesNotExist()
        // With nothing left this month, the summary points at the next payment instead.
        hero().assert(stateDescriptionContains("$0.00, Next: Gym · $18.50 on 3 November"))
        compose.onNodeWithText("Spotify deleted").assertIsDisplayed()

        compose.onNodeWithText("Undo").performClick()

        row("Spotify").assertExists()
        assertEquals(setOf("Spotify", "Gym"), repository.subscriptions.value.map { it.name }.toSet())
        assertEquals(spotify.id, repository.subscriptions.value.first { it.name == "Spotify" }.id)
    }

    @Test fun swipingRightOpensTheEditorAndLeavesTheRow() {
        launch(testSubscription(name = "Spotify", price = 13.99, startDate = date(2025, 3, 8)))

        row("Spotify").performTouchInput { swipeRight() }

        compose.onNodeWithText("Edit subscription").assertIsDisplayed()
        field("Name").assert(hasText("Spotify"))
        assertEquals(1, repository.subscriptions.value.size)
    }

    @Test fun spendingShowsEachShareAndUpcomingSubscriptionsSeparately() {
        launch(
            testSubscription(name = "Netflix", price = 20.0, startDate = date(2025, 3, 18)),
            testSubscription(name = "Spotify", price = 10.0, startDate = date(2025, 3, 8)),
            testSubscription(name = "Later", price = 5.0, startDate = date(2026, 10, 28)),
        )
        compose.onNodeWithContentDescription("Spending").performClick()

        compose.onNodeWithContentDescription("Projected per year").assert(
            stateDescriptionContains("$360.00, $30.00 per month · $0.99 per day, Across 2 paid subscriptions, $60.00 per year starting 28 Oct")
        )
        compose.onNode(hasContentDescription("Netflix") and stateDescriptionContains("$240.00 per year, 67% of projected spending")).assertExists()
        compose.onNode(hasContentDescription("Spotify") and stateDescriptionContains("33% of projected spending")).assertExists()
        compose.onNode(hasContentDescription("Later") and stateDescriptionContains("not included in projected spending yet")).performClick()
        compose.onNodeWithText("Paid so far").assertIsDisplayed()
    }

    @Test fun changingTheSortOrderInSettingsReordersHome() {
        launch(
            testSubscription(name = "Bravo", price = 50.0, startDate = date(2026, 1, 8)),
            testSubscription(name = "Alpha", price = 5.0, startDate = date(2026, 1, 20)),
        )
        fun rowTops() = listOf("Alpha", "Bravo").associateWith { row(it).fetchSemanticsNode().boundsInRoot.top }
        assertTrue("Bravo renews first, so it leads", rowTops().getValue("Bravo") < rowTops().getValue("Alpha"))

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(hasContentDescription("Sort by") and stateDescriptionContains("Next payment")).performClick()
        compose.onNodeWithText("Name: A to Z").performClick()
        compose.onNodeWithContentDescription("Home").performClick()

        assertTrue("Alpha leads by name", rowTops().getValue("Alpha") < rowTops().getValue("Bravo"))
    }

    @Test fun privacyOpensFromSettingsAndBackReturns() {
        launch()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Stored on this device").performClick()
        compose.onNodeWithText("Your data stays yours").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Renewal reminders").assertIsDisplayed()
    }
}
