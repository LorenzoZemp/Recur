package com.lorenzozemp.recur

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.ui.RecurApp
import com.lorenzozemp.recur.ui.RecurViewModel
import com.lorenzozemp.recur.ui.theme.RecurTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RecurViewModel by viewModels {
        (application as RecurApplication).container.viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val darkTheme = when (state.preferences.appearance) {
                AppAppearance.System -> isSystemInDarkTheme()
                AppAppearance.Light -> false
                AppAppearance.Dark -> true
            }
            // The status and navigation bar icons follow the app's theme, not the
            // phone's: choosing Dark here on a light phone would otherwise leave
            // dark icons on dark paper.
            DisposableEffect(darkTheme) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            RecurTheme(darkTheme = darkTheme, useWallpaperColors = state.preferences.useWallpaperColors) {
                RecurApp(viewModel)
            }
        }
    }
}
