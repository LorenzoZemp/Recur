package com.lorenzozemp.recur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.lorenzozemp.recur.ui.paper.PaperScreen
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurTheme
import com.lorenzozemp.recur.ui.theme.RecurType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RecurTheme {
                // Placeholder until the Home screen lands: it proves the paper,
                // the type scale and the rounded money face are wired up.
                PaperScreen {
                    Column(
                        modifier = Modifier
                            .safeDrawingPadding()
                            .padding(horizontal = RecurDimens.space6, vertical = RecurDimens.space7)
                    ) {
                        Text("Subscriptions", style = RecurType.headlineLargeEmphasized)
                        Text(
                            "Due by 31 October",
                            style = RecurType.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = RecurDimens.space7, bottom = RecurDimens.space3),
                        )
                        Text("$0.00", style = RecurType.displayMedium)
                        Text(
                            "Add a subscription to start tracking recurring payments.",
                            style = RecurType.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = RecurDimens.space2),
                        )
                    }
                }
            }
        }
    }
}
