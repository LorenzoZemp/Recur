package com.lorenzozemp.recur

import android.app.Application
import android.content.res.Configuration
import com.github.takahirom.roborazzi.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RenderPreviewsTest {
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun render() {
        val output = File("build/previews")
        check(output.deleteRecursively() && output.mkdirs())
        val previews = AndroidComposablePreviewScanner()
            .scanPackageTrees("com.lorenzozemp.recur")
            .includePrivatePreviews()
            .getPreviews()

        for (preview in previews) {
            val info = preview.previewInfo
            val night = info.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val name = listOfNotNull(
                preview.declaringClass.substringAfterLast('.'),
                preview.methodName,
                info.name.takeIf { it.isNotBlank() },
                preview.previewIndex,
                if (night) "dark" else "light",
            ).joinToString("-").replace(Regex("[^A-Za-z0-9._-]+"), "_")
            val file = output.resolve("$name.png")
            check(!file.exists()) { "Duplicate $name. Give each @Preview a unique name." }
            val options = RoborazziComposeOptions {
                inspectionMode(true)
                size(info.widthDp, info.heightDp)
                uiMode(info.uiMode)
                fontScale(info.fontScale)
                if (info.locale.isNotBlank()) locale(info.locale)
                background(info.showBackground, info.backgroundColor)
            }
            captureRoboImage(file = file, roborazziComposeOptions = options) { preview() }
            check(file.isFile) { "Missing render for $name" }
        }
    }
}
