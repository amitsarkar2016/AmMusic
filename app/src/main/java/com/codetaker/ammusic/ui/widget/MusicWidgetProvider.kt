package com.codetaker.ammusic.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.codetaker.ammusic.R
import com.codetaker.ammusic.services.MusicService
import com.codetaker.ammusic.ui.main.MainActivity

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgets(context, null, null, false)
    }

    @OptIn(UnstableApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_PLAY_PAUSE || action == ACTION_NEXT || action == ACTION_PREV) {
            val serviceIntent = Intent(context, MusicService::class.java).apply {
                this.action = action
            }
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.codetaker.ammusic.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.codetaker.ammusic.widget.NEXT"
        const val ACTION_PREV = "com.codetaker.ammusic.widget.PREV"

        fun updateWidgets(
            context: Context,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MusicWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (widgetId in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_music_player).apply {
                    setTextViewText(
                        R.id.widgetTitle,
                        title?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
                    )
                    setTextViewText(
                        R.id.widgetArtist,
                        artist?.takeIf { it.isNotBlank() } ?: context.getString(R.string.widget_idle)
                    )
                    setImageViewResource(
                        R.id.widgetPlayPauseBtn,
                        if (isPlaying) R.drawable.ic_pause_button else R.drawable.ic_play_button
                    )
                    setOnClickPendingIntent(R.id.widgetRoot, openIntent)
                    setOnClickPendingIntent(
                        R.id.widgetPrevBtn,
                        actionPendingIntent(context, 1, ACTION_PREV)
                    )
                    setOnClickPendingIntent(
                        R.id.widgetPlayPauseBtn,
                        actionPendingIntent(context, 2, ACTION_PLAY_PAUSE)
                    )
                    setOnClickPendingIntent(
                        R.id.widgetNextBtn,
                        actionPendingIntent(context, 3, ACTION_NEXT)
                    )
                }
                manager.updateAppWidget(widgetId, views)
            }
        }

        private fun actionPendingIntent(
            context: Context,
            requestCode: Int,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, MusicWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
