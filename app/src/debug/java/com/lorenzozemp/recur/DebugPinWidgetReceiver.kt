package com.lorenzozemp.recur

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Asks the launcher to add one of Recur's widgets to the home screen, so a
 * widget can be placed from the command line for screenshots and journeys.
 * Recur must be on screen, or Android ignores the request. The launcher then
 * shows its own "Add to home screen" prompt, which still has to be tapped.
 *
 * This file lives in the debug source set, so it is not part of a release
 * build. Run it with:
 * adb shell am broadcast -n com.lorenzozemp.recur/.DebugPinWidgetReceiver --es widget Payments
 * where widget is Payments, Pill, Arch, Clover or Calendar.
 */
class DebugPinWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val widget = intent.getStringExtra("widget") ?: return
        val provider = ComponentName(context.packageName, "${context.packageName}.widget.${widget}WidgetReceiver")
        AppWidgetManager.getInstance(context).requestPinAppWidget(provider, null, null)
    }
}
