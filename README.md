<h1 align="center">Recur for Android</h1>

<p align="center">
  A calm little app for keeping an eye on your recurring payments.<br>
  See what's due, what it all costs in a year, and when each payment lands.
</p>

<p align="center">
  <a href="https://github.com/LorenzoZemp/Recur-Android/releases/latest">
    <img src="https://img.shields.io/github/v/release/LorenzoZemp/Recur-Android?label=release&color=546346" alt="Latest GitHub release">
  </a>
  <a href="https://github.com/LorenzoZemp/Recur-Android/actions/workflows/ci.yml">
    <img src="https://github.com/LorenzoZemp/Recur-Android/actions/workflows/ci.yml/badge.svg" alt="CI status">
  </a>
  <img src="https://img.shields.io/badge/Android-14%2B%20(API%2034)-3DDC84?logo=android&logoColor=white" alt="Android 14+ (API 34)">
  <img src="https://img.shields.io/badge/Kotlin-Compose%20%C2%B7%20M3%20Expressive-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Jetpack Compose, Material 3 Expressive">
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/phone-home-dark.png">
    <img src="docs/screenshots/phone-home-light.png" width="180" alt="Payments list with what is due by the end of the month">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/phone-spending-dark.png">
    <img src="docs/screenshots/phone-spending-light.png" width="180" alt="Spending breakdown by projected yearly cost">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/phone-calendar-overview-dark.png">
    <img src="docs/screenshots/phone-calendar-overview-light.png" width="180" alt="Minimised calendar dot overview with every payment this month">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/phone-calendar-expanded-dark.png">
    <img src="docs/screenshots/phone-calendar-expanded-light.png" width="180" alt="Expanded monthly calendar with a selected payment day">
  </picture>
</p>

Recur - a calm and private recurring payment tracker, built natively in Kotlin and Jetpack Compose on Material 3 Expressive. Free, open source under the GNU General Public License v3.0, and distributed directly as a signed APK on GitHub with no Google Play dependencies.

## Install

Download the latest signed APK from [GitHub Releases](https://github.com/LorenzoZemp/Recur-Android/releases/latest) and install it on your device.

- Requires **Android 14 (API 34) or later**
- Free and open source — no accounts, subscriptions, ads, tip jar, or Google Play Services required

## What it does

- **Payments**: track subscriptions, rent, loans, utilities, and other recurring bills across weekly, fortnightly, monthly, quarterly, half-yearly, and yearly schedules. See what is still due by the end of the month, swipe rows to edit or delete with Undo, set optional end dates, and keep finished schedules in a collapsible **Ended** section.
- **Spending**: see your projected yearly, monthly, and daily cost alongside each payment's share of total spending. Future-dated payments stay separated until they begin.
- **Calendar**: view every scheduled payment for the month. Switch between a full monthly grid (with per-day payment details) and a compact dot overview.
- **Home-screen widgets**: five Jetpack Glance widgets — **Payments**, **Payments pill**, **Arch**, **Clover**, and **Calendar** — with light and dark picker previews.
- **Payment reminders**: optional local notifications configured per payment. Recur keeps a single `AlarmManager` alarm for the next due reminder and restores it after a restart, app update, or clock/time-zone change.
- **Currencies**: follow your device region (**Auto**) or pick from 24 built-in currencies. Switching currencies relabels amounts without converting them and handles zero-decimal currencies such as JPY and KRW.
- **Paper & Material You**: a textured paper canvas with frosted-glass floating controls powered by Haze. Choose **System**, **Light**, or **Dark** appearance, or turn on **Wallpaper colours** to match your system palette.
- **Foldables & tablets**: wide windows (`≥ 600dp`, including unfolded foldables in portrait or landscape) centre content in a comfortable `640dp` column and stand the floating toolbar vertically in a bottom corner, with a **Toolbar side** setting (Left or Right).
- **Private & offline**: all data lives on-device in Room and DataStore. No accounts, no servers, no analytics, no Google Play dependencies, and excluded from Google cloud backups.

## Screenshots

### Phone — Light

<p align="center">
  <img src="docs/screenshots/phone-home-light.png" width="180" alt="Phone light: Payments">
  <img src="docs/screenshots/phone-spending-light.png" width="180" alt="Phone light: Spending">
  <img src="docs/screenshots/phone-calendar-overview-light.png" width="180" alt="Phone light: Calendar overview">
</p>
<p align="center">
  <img src="docs/screenshots/phone-calendar-expanded-light.png" width="180" alt="Phone light: Calendar expanded">
  <img src="docs/screenshots/phone-detail-light.png" width="180" alt="Phone light: Payment detail sheet">
  <img src="docs/screenshots/phone-settings-light.png" width="180" alt="Phone light: Settings">
</p>

### Phone — Dark

<p align="center">
  <img src="docs/screenshots/phone-home-dark.png" width="180" alt="Phone dark: Payments">
  <img src="docs/screenshots/phone-spending-dark.png" width="180" alt="Phone dark: Spending">
  <img src="docs/screenshots/phone-calendar-overview-dark.png" width="180" alt="Phone dark: Calendar overview">
</p>
<p align="center">
  <img src="docs/screenshots/phone-calendar-expanded-dark.png" width="180" alt="Phone dark: Calendar expanded">
  <img src="docs/screenshots/phone-detail-dark.png" width="180" alt="Phone dark: Payment detail sheet">
  <img src="docs/screenshots/phone-settings-dark.png" width="180" alt="Phone dark: Settings">
</p>

### Foldable — Light

<p align="center">
  <img src="docs/screenshots/foldable-home-light.png" width="360" alt="Foldable light: Payments with vertical corner toolbar">
  <img src="docs/screenshots/foldable-spending-light.png" width="360" alt="Foldable light: Spending with vertical corner toolbar">
</p>
<p align="center">
  <img src="docs/screenshots/foldable-calendar-light.png" width="360" alt="Foldable light: Calendar expanded with vertical corner toolbar">
  <img src="docs/screenshots/foldable-settings-light.png" width="360" alt="Foldable light: Settings with Toolbar side option">
</p>

### Foldable — Dark

<p align="center">
  <img src="docs/screenshots/foldable-home-dark.png" width="360" alt="Foldable dark: Payments with vertical corner toolbar">
  <img src="docs/screenshots/foldable-spending-dark.png" width="360" alt="Foldable dark: Spending with vertical corner toolbar">
</p>
<p align="center">
  <img src="docs/screenshots/foldable-calendar-dark.png" width="360" alt="Foldable dark: Calendar expanded with vertical corner toolbar">
  <img src="docs/screenshots/foldable-settings-dark.png" width="360" alt="Foldable dark: Settings with Toolbar side option">
</p>

## Built with

Kotlin · Jetpack Compose · Material 3 Expressive · Haze · Room · DataStore · Glance · WorkManager · AlarmManager

- **One-way data flow.** A single `RecurViewModel` owns state. Screens call named actions and never write to the database directly.
- **Pure Kotlin billing maths.** Dates are calendar days calculated from each payment's start date (with optional end date), so month-ends stay accurate and unit tests run on a fixed date.
- **Single-alarm reminders.** One `AlarmManager` alarm tracks the next upcoming reminder and is rescheduled on boot, app update, time, or time-zone changes.
- **No Play dependencies.** No Google Play Billing, Play Services, or external SDKs.

## Building & Running

Open the folder in Android Studio and run the **app** configuration on an Android 14 (API 34) or later emulator or device.

From a terminal on macOS without a system Java, point Gradle at Android Studio's bundled JBR:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

```bash
# Build and install a debug build on a connected device or emulator
./gradlew :app:installDebug

# Build the shrunk (R8) unsigned release APK
./gradlew :app:assembleRelease
```

To produce a signed APK for GitHub Releases, open **Build → Generate Signed App Bundle or APK** in Android Studio, choose **APK**, and sign with your release keystore.

## Checking it

Unit tests cover the pure logic: billing dates, end dates, analytics, the calendar, reminders, sorting, currencies, navigation layout, and the view model. They need no emulator:

```bash
./gradlew :app:testDebugUnitTest
```

Run Android lint locally:

```bash
./gradlew :app:lintDebug
```

GitHub Actions runs unit tests, lint, and the shrunk release build on every pull request and every push to `main` (`.github/workflows/ci.yml`).

### Journeys

Screens are verified with [Journeys](https://developer.android.com/tools/agents/android-cli/journeys): plain-language scripts in `journeys/` executed on an emulator using [Android CLI](https://developer.android.com/tools/agents/android-cli) (`android run`, `android layout`, `android screen`).

With a debug build installed, seed the start state named in each journey:

```bash
# Empty app
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ez clear true

# Six sample subscriptions
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver

# Larger showcase set (rent, bills, and subscriptions — used for README screenshots)
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ez showcase true

# Six samples plus "Reminder test", due today with its reminder 4 minutes away
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ei reminderInMinutes 4

# Six samples plus an ended loan and a course with three weekly payments left
adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver --ez endDates true
```

The reminder journeys (`journeys/reminders-*.journey.xml`) start from a fresh install where Android has not yet asked for notification permission (`adb shell pm clear com.lorenzozemp.recur`). Because reminders use inexact alarms, `reminder-notification` can take up to ten minutes after the scheduled reminder time.

### Foldables & tablets

On unfolded foldables and tablets the toolbar stands upright in a bottom corner, and **Toolbar side** in Settings selects left or right. The foldable journeys (`foldable-*.journey.xml`, `toolbar-side`, `fold-and-unfold`) use the `Resizable_Experimental` emulator:

```bash
# Unfolded size, fold, and unfold
adb emu resize-display 1
adb emu fold
adb emu unfold

# Portrait (1) or landscape (0)
adb shell settings put system user_rotation 1
```

### Widgets

Widget journeys (`journeys/widget-*.journey.xml`) start with a widget pinned to the home screen. With a debug build installed and Recur open:

```bash
# Payments, Pill, Arch, Clover, or Calendar
adb shell am broadcast -n com.lorenzozemp.recur/.DebugPinWidgetReceiver --es widget Payments
```

#### Picker previews

On Android 15 and later, Recur publishes live widget previews to the picker and re-publishes them if the system drops them. Android 14 (and newer versions before first launch) shows static previews from `res/drawable-nodpi` and `res/drawable-night-nodpi`. To redraw them after changing a widget's appearance:

```bash
adb shell am start -W -n com.lorenzozemp.recur/.DebugRenderPreviewsActivity
# Wait for "RecurPreviews: done" in logcat, then
adb pull /sdcard/Android/data/com.lorenzozemp.recur/files/previews
for f in previews/light/*.png; do cwebp -lossless -exact "$f" -o app/src/main/res/drawable-nodpi/$(basename "$f" .png).webp; done
for f in previews/dark/*.png; do cwebp -lossless -exact "$f" -o app/src/main/res/drawable-night-nodpi/$(basename "$f" .png).webp; done
```

## Layout

```text
app/src/main/java/com/lorenzozemp/recur/
  domain/      Billing schedule, analytics, calendar, reminders planner. Plain Kotlin.
  data/        Room database, DataStore preferences, date and region source
  reminders/   Alarm scheduling and notifications
  ui/          View model, navigation layout, and screens
  ui/paper/    Shared components: paper canvas, glass chrome, rows, toolbar
  widget/      Home-screen widgets built with Jetpack Glance
app/src/test/         Unit tests and fakes
docs/screenshots/     Phone and foldable screenshots (light and dark)
fastlane/             Store listing metadata for F-Droid
journeys/             Plain-language journeys run with Android CLI
licenses/             Font licence (Google Sans Flex)
```

## License

Recur is licensed under the GNU General Public License v3.0. See [`LICENSE`](LICENSE).

The bundled Google Sans Flex font stays under the SIL Open Font License (`licenses/GoogleSansFlex-OFL.txt`).
