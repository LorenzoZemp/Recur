# Render Compose previews

From the repository root with JDK 25 and Android SDK 37 installed, run

```sh
./gradlew :app:testDebugUnitTest -PrenderPreviews
```

This runs only the preview renderer on the JVM. The first run downloads the
Robolectric Android runtime. Each run replaces the contents of
`app/build/previews/` (already ignored). Zero previews is a successful run
with an empty directory. Pull requests upload `compose-previews` for three
days when there are PNGs.

## Add a preview

In `app/src/main` or `app/src/debug`, under `com.lorenzozemp.recur`, annotate
a top-level composable. Use sample state and let the theme follow system
dark mode. For example, in the same package as `PrivacyScreen`:

```kotlin
import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.ui.theme.RecurTheme

@Preview(name = "Phone")
@Preview(name = "Phone", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PrivacyPreview() {
    RecurTheme { Surface { PrivacyScreen(PaddingValues(0.dp), onBack = {}) } }
}
```

In `PrivacyScreen.kt` these produce `PrivacyScreenKt-PrivacyPreview-Phone-light.png`
and `PrivacyScreenKt-PrivacyPreview-Phone-dark.png`. The name is optional.
Parameter cases include their index. Use distinct names for variants of the
same function and mode. Punctuation and spaces are normalized for filenames.

The default device is 390 × 844 dp at 2× density. Use `widthDp`, `heightDp`,
`uiMode`, `locale`, `fontScale`, `showBackground` and `backgroundColor` to
customize renders. Device profiles, system bars, wallpaper and per-preview
API selection are outside this renderer's scope.

## Tooling and dependency locks

Roborazzi and ComposablePreviewScanner run in the existing debug unit-test task with Robolectric 4.18.1 on API 37, without a screenshot plugin. Pin Espresso 3.7.0 because the transitive 3.5.1 calls the removed `InputManager.getInstance()` on API 37.
Paparazzi with the same scanner would add its Gradle plugin and Layoutlib runtime and resource setup.

After PR #5 merges, rebase onto main, run
`./gradlew :app:dependencies --write-locks` and commit the resulting changes
to `app/gradle.lockfile` and, if changed, `settings-gradle.lockfile`.
Check debug and release compile/runtime classpaths for the preview annotation
and `debugUnitTestCompileClasspath` and `debugUnitTestRuntimeClasspath` for the
renderer. Robolectric downloads its Android runtime separately from Gradle.
