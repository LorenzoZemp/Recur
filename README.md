<h1 align="center">Recur for Android</h1>

<p align="center">
  A calm little app for keeping an eye on your recurring payments.<br>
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

- **Payments**: everything you pay for on a schedule, with what's still due before the end of the month.
- **Spending**: your yearly, monthly and daily cost, and each payment's share of it.
- **Calendar**: every payment in the month. Drag the card down for the full grid, or up for a dot overview.
- **Reminders**: a heads-up before each payment, set per payment.

Everything stays on your device. No accounts, no servers, and no cloud backup.

## Built with

Kotlin · Jetpack Compose · Material 3 Expressive · Room · DataStore · AlarmManager

- **One-way data flow.** A single view model owns state. Screens call named actions and never write to the database directly.
- **Billing maths stays pure.** Dates are calendar days worked out from the start date, so month-ends stay correct, and the unit tests use a fixed date.
- **One alarm for reminders.** The app keeps a single alarm for the next reminder and sets it again after a restart or a clock change.

## Running it

Open the folder in Android Studio and run the **app** configuration on an Android 14 (API 34) or later emulator or device.

## Checking it

Unit tests cover the logic: billing dates, analytics, the calendar, reminders, sorting and the view model. They need no emulator:

```bash
./gradlew :app:testDebugUnitTest
```

GitHub Actions runs those tests, lint and a release build on every pull request and every push to `main` (`.github/workflows/ci.yml`).

The screens have no written UI tests. They are checked with [Journeys](https://developer.android.com/tools/agents/android-cli/journeys): plain-language scripts in `journeys/` that an AI agent carries out on an emulator using [Android CLI](https://developer.android.com/tools/agents/android-cli) (`android run`, `android layout`, `android screen`).

Each journey names its start state. With a debug build installed, set it with:

```bash
# Empty app
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ez clear true

# The six sample subscriptions
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver

# The six samples plus "Reminder test", due today with its reminder 4 minutes away
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ei reminderInMinutes 4

# The six samples plus a loan that has ended and a course with three weekly payments left
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ez endDates true
```

The reminder journeys (`reminders-*.journey.xml`) start from a fresh install, so Android has not yet asked about notifications. `adb shell pm clear com.lorenzozemp.recur` gets back to that. Reminders use inexact alarms, so `reminder-notification` can take up to ten minutes after the reminder time.

### Foldables and tablets

On an unfolded phone or a tablet the toolbar moves into a bottom corner, and **Toolbar side** in Settings picks which one. The journeys for this (`foldable-*.journey.xml`, `toolbar-side`, `fold-and-unfold`) start on an unfolded foldable. The resizable emulator can stand in for one:

```bash
# Unfolded size, then fold and unfold
adb emu resize-display 1
adb emu fold
adb emu unfold

# Portrait (1) or landscape (0) on the unfolded screen
adb shell settings put system user_rotation 1
```

`phone-landscape.journey.xml` runs on an ordinary phone, where the setting is hidden.

### Widgets

The home-screen widgets have journeys too (`journeys/widget-*.journey.xml`). Each one starts with a widget already on the home screen. With a debug build installed and Recur open, ask the launcher to add one, then tap "Add to home screen" in the prompt it shows:

```bash
# Payments, Pill, Arch, Clover or Calendar
adb shell am broadcast -n com.lorenzozemp.recur/.DebugPinWidgetReceiver --es widget Payments
```

Pressing Home afterwards lands on the first home page; the new widget is usually on the next one. `widget-previews` is the exception: it starts from a fresh install that has never been opened.

#### Picker previews

On Android 15 and later, Recur sends the widget picker a live picture of each widget, and sends it again whenever Android has dropped it. Android 14, and newer versions before Recur's first launch, show fixed pictures from `res/drawable-nodpi` and `res/drawable-night-nodpi` instead. When a widget's look changes, redraw them on the Pixel emulator (3x density) and copy them back in as lossless WebP:

```bash
adb shell am start -W -n com.lorenzozemp.recur/.DebugRenderPreviewsActivity
# Wait for "RecurPreviews: done" in logcat, then
adb pull /sdcard/Android/data/com.lorenzozemp.recur/files/previews
for f in previews/light/*.png; do cwebp -lossless -exact "$f" -o app/src/main/res/drawable-nodpi/$(basename "$f" .png).webp; done
for f in previews/dark/*.png; do cwebp -lossless -exact "$f" -o app/src/main/res/drawable-night-nodpi/$(basename "$f" .png).webp; done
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
  widget/      Home-screen widgets, built with Glance
app/src/test/         Unit tests and their fakes
journeys/             Plain-language journeys, run with Android CLI
licenses/             Font licence
```
