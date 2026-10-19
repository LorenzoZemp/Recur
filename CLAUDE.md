# Recur for Android

Native Kotlin + Jetpack Compose port of Recur for iPhone (`~/Developer/SubTrack`). Behaviour follows the iOS app (reference in `../ios-reference/`); the look follows the Recur Android design system (`../design-system/`, `../recur-android-design-system.html`). Architecture and layout are in the README.

## Verify

Used by `/verify`. Commands for start states, foldables and widgets are in the README ("Checking it").

- **Gradle:** needs `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` (set in `.claude/settings.local.json` `env` if present, otherwise prefix the command). Unit tests: `./gradlew :app:testDebugUnitTest`.
- **Package:** `com.lorenzozemp.recur`.
- **Devices** (one at a time):
  - Phone: `Pixel_API_34`. Use it for every journey unless it names a foldable.
  - Foldable / large screen: `Resizable_Experimental`, with `adb emu resize-display 1` for the unfolded size and `adb emu fold` / `unfold`.
- **Start states:** each journey's `<description>` names one. Empty app → `DebugSeedReceiver --ez clear true`; six samples → `DebugSeedReceiver`; end dates → `--ez endDates true`; reminder due → `--ei reminderInMinutes 4`; never asked about notifications → `adb shell pm clear com.lorenzozemp.recur`; never opened → `adb uninstall com.lorenzozemp.recur`, then install; widgets → `DebugPinWidgetReceiver --es widget <Payments|Pill|Arch|Clover|Calendar>`.
- **Slow journey:** `reminder-notification` can take up to ten minutes (inexact alarms). Only run it when `reminders/` changed or at release level.
- **Results:** `../journey-results-<YYYY-MM-DD>/` (add a suffix such as `-2` if today's folder exists).
- **No Compose previews**, so skip the preview step.

### Journey map

Pick journeys by changed path (under `app/src/main/java/com/lorenzozemp/recur/`):

| Changed | Journeys |
|---|---|
| `ui/editor/` | add-and-edit-subscription, discard-changes, draft-survives-background, empty-form-validation, price-validation, future-start, end-date, end-before-start |
| `ui/emoji/` | emoji-picker |
| `ui/home/` | empty-home, sort-order, swipe-actions, ended-payments |
| `ui/detail/` | delete-from-detail, ended-payments |
| `ui/calendar/` | calendar, calendar-day |
| `ui/spending/` | spending |
| `ui/settings/` | the settings journey for the changed row: appearance, currency, privacy, privacy-policy-link, reminders-switch, toolbar-side, tip-jar |
| `ui/theme/` | appearance, plus theme screenshots of Home, Spending and Calendar |
| `ui/paper/`, `ui/NavigationLayout.kt`, `ui/RecurApp.kt` | phone-landscape, foldable-portrait, foldable-landscape, fold-and-unfold, toolbar-side |
| `widget/` | widget-* for the changed widget, plus widget-follows-app |
| `reminders/` | reminders-switch, reminders-denied, reminder-notification |
| `billing/` | tip-jar |
| `domain/`, `data/` | unit tests, plus the journeys for the screens that show the changed value (e.g. billing dates → add-and-edit-subscription, end-date, calendar, spending) |
| `app/src/debug/` only | build and unit tests; no journeys |
