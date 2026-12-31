plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.lorenzozemp.recur"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.lorenzozemp.recur"
        minSdk = 34
        targetSdk = 37
        versionCode = 7
        versionName = "1.0.1"
    }

    androidResources {
        localeFilters += listOf("en")
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/**/LICENSE.txt",
                "META-INF/*.version",
                "DebugProbesKt.bin",
            )
        }
    }

    buildTypes {
        release {
            optimization {
                // Shrinks and optimises the whole app together. The template
                // limited this to library packages, which left Recur's own
                // classes pointing at Kotlin internals the shrinker had hidden,
                // and the release build crashed on launch.
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    // Room writes each schema version here so migrations can be tested later.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    "testDebugImplementation"(libs.roborazzi.core)
    "testDebugImplementation"(libs.robolectric)
    "testDebugImplementation"(libs.roborazzi.compose)
    "testDebugImplementation"(libs.preview.scanner)
    // Roborazzi brings Espresso 3.5.1, which calls InputManager.getInstance() on API 37.
    "testDebugRuntimeOnly"(libs.androidx.espresso.core)
}

// Present with no value (-PrenderPreviews) or "true" turns rendering on; "false" leaves it off.
val renderPreviews = providers.gradleProperty("renderPreviews").orNull in listOf("", "true")
android.testOptions.unitTests.isIncludeAndroidResources = renderPreviews

tasks.withType<Test>().configureEach {
    if (renderPreviews && name == "testDebugUnitTest") {
        filter.includeTestsMatching("com.lorenzozemp.recur.RenderPreviewsTest")
        systemProperty("roborazzi.test.record", "true")
        // Pin the timezone so previews that show dates or times render the same everywhere.
        systemProperty("user.timezone", "UTC")
        outputs.upToDateWhen { false }
    } else {
        exclude("**/RenderPreviewsTest.class")
    }
}
