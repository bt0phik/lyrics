package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.LyricPulseApp

class LyricsAppWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT_LINE = "com.example.widget.ACTION_NEXT_LINE"
        const val ACTION_PREV_LINE = "com.example.widget.ACTION_PREV_LINE"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? LyricPulseApp ?: return
        app.playbackController.refreshWidgetsNow()
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val app = context.applicationContext as? LyricPulseApp ?: return
        app.playbackController.refreshWidgetsNow()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? LyricPulseApp ?: return
        val controller = app.playbackController

        when (intent.action) {
            ACTION_PLAY_PAUSE -> controller.togglePlayPause()
            ACTION_NEXT_LINE -> controller.stepLine(1)
            ACTION_PREV_LINE -> controller.stepLine(-1)
        }
    }
}
