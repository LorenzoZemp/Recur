package com.lorenzozemp.recur

import android.os.Bundle
import android.content.Context
import android.content.Intent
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
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val viewModel: RecurViewModel by viewModels {
        (application as RecurApplication).container.viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Opened from a reminder or a widget before the app was running.
        if (savedInstanceState == null) handleLaunch(intent)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            if (!state.isLoaded) return@setContent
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

    /** A reminder or a widget was tapped while the app was already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunch(intent)
    }

    private fun handleLaunch(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ADD_SUBSCRIPTION, false) == true) {
            viewModel.presentAdd()
            // Otherwise turning the phone would open a second blank editor.
            intent.removeExtra(EXTRA_ADD_SUBSCRIPTION)
            return
        }
        val id = intent?.getStringExtra(EXTRA_SUBSCRIPTION_ID) ?: return
        intent.removeExtra(EXTRA_SUBSCRIPTION_ID)
        runCatching { UUID.fromString(id) }.getOrNull()?.let(viewModel::openFromReminder)
    }

    companion object {
        private const val EXTRA_SUBSCRIPTION_ID = "subscriptionId"
        private const val EXTRA_ADD_SUBSCRIPTION = "addSubscription"

        /** The intent a reminder notification uses to open Recur on one subscription. */
        fun openSubscriptionIntent(context: Context, id: UUID): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_SUBSCRIPTION_ID, id.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        /** Opens Recur as it was left. Used by a widget's background. */
        fun openAppIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        /** Opens Recur with a blank new-subscription editor. Used by a widget's add button. */
        fun addSubscriptionIntent(context: Context): Intent =
            openAppIntent(context).putExtra(EXTRA_ADD_SUBSCRIPTION, true)
    }
}
