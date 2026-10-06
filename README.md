<h1 align="center">Recur for Android</h1>

<p align="center">
  A calm little app for keeping an eye on your subscriptions.<br>
  See what's due, what it all costs in a year, and when each payment lands.
</p>

<p align="center">
  <img src="docs/progress/p3-home.png" width="180" alt="Subscriptions list with what's due by the end of the month">
  <img src="docs/progress/p4-spending.png" width="180" alt="Spending breakdown by yearly cost">
  <img src="docs/progress/p5-calendar-minimised.png" width="180" alt="Minimised calendar with every payment this month">
  <img src="docs/progress/p5-calendar-expanded.png" width="180" alt="Full calendar with a selected day">
</p>

The Android version of [Recur for iPhone](https://github.com/LorenzoZemp/SubTrack), rebuilt natively in Kotlin and Jetpack Compose on Material 3 Expressive. The behaviour follows the iOS app; the look follows the Recur Android design system.

## What it does

- **Subscriptions**: everything you pay for, with what's still due before the end of the month.
- **Spending**: your yearly, monthly and daily cost, and each subscription's share of it.
- **Calendar**: every payment in the month. Drag the card down for the full grid, or up for a dot overview.
- **Reminders**: a heads-up before each renewal, set per subscription.

Everything stays on your device. No accounts, no servers, and no cloud backup.

## Built with

Kotlin · Jetpack Compose · Material 3 Expressive · Room · DataStore · AlarmManager

- **One-way data flow.** A single view model owns state. Screens call named actions and never write to the database directly.
- **Billing maths stays pure.** Dates are calendar days worked out from the start date, so month-ends stay correct, and the tests use a fixed date.
- **One alarm for reminders.** The app keeps a single alarm for the next reminder and sets it again after a restart or a clock change.

## Running it

Open the folder in Android Studio and run the **app** configuration on an Android 16 (API 36) or later emulator or device.

```bash
# Unit tests (no emulator needed)
./gradlew :app:testDebugUnitTest

# End-to-end UI tests (needs a running emulator)
./gradlew :app:connectedDebugAndroidTest
```

From a terminal without a system Java, point Gradle at Android Studio's:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

Debug builds can fill the app with sample subscriptions for screenshots:

```bash
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver
```

## Layout

```
app/src/main/java/com/lorenzozemp/recur/
  domain/      Billing schedule, analytics, calendar, reminders planner. Plain Kotlin.
  data/        Room database, preferences, and the date and region source
  reminders/   Alarm scheduling and notifications
  ui/          View model and screens
  ui/paper/    Shared components: paper screen, rows, toolbar
app/src/test/         Unit tests
app/src/androidTest/  End-to-end UI tests
app/src/sharedTest/   Fakes used by both
licenses/             Font licence
```
