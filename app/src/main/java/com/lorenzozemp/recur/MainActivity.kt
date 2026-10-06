package com.lorenzozemp.recur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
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
            RecurTheme(darkTheme = darkTheme) {
                RecurApp(viewModel)
            }
        }
    }
}
