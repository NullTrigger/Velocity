/*
 * Copyright (C) 2026 The Velocity Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import app.nodes.MainActivity
import app.nodes.R
import app.nodes.playback.PlayerUiState
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Shared snapshot and renderer for all Velocity home-screen widgets.
 *
 * State is mirrored into SharedPreferences so widgets still render the last
 * played song immediately after launcher refresh or process restart.
 */
object VelocityWidgetUpdater {

    const val ACTION_PLAY_PAUSE = "app.nodes.widget.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "app.nodes.widget.ACTION_NEXT"
    const val ACTION_PREVIOUS = "app.nodes.widget.ACTION_PREVIOUS"

    private const val PREFS_NAME = "velocity_widget_state"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ARTWORK_URI = "artwork_uri"
    private const val KEY_IS_PLAYING = "is_playing"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastArtworkUri: String? = null

    @Volatile
    private var lastArtworkBitmap: Bitmap? = null

    private data class WidgetSnapshot(
        val title: String,
        val artist: String,
        val artworkUri: String?,
        val isPlaying: Boolean,
    )

    fun onState(context: Context, state: PlayerUiState) {
        val track = state.current
        val snapshot = WidgetSnapshot(
            title = track?.title?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_idle_title),
            artist = track?.artist?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_idle_artist),
            artworkUri = track?.artworkUri,
            isPlaying = state.isPlaying,
        )
        saveSnapshot(context, snapshot)
        renderAll(context, snapshot)
    }

    fun refreshAll(context: Context) {
        renderAll(context, loadSnapshot(context))
    }

    private fun renderAll(context: Context, snapshot: WidgetSnapshot) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val hasAny = listOf(
            VelocityMiniWidgetProvider::class.java,
            VelocityCardWidgetProvider::class.java,
            VelocitySquareWidgetProvider::class.java,
            VelocityGlassWidgetProvider::class.java,
            VelocityNowPlayingWidgetProvider::class.java,
        ).any { provider ->
            manager.getAppWidgetIds(ComponentName(appContext, provider)).isNotEmpty()
        }
        if (!hasAny) return

        // Paint immediately with cached artwork (or placeholder), then fetch if needed.
        val cached = if (snapshot.artworkUri != null && snapshot.artworkUri == lastArtworkUri) {
            lastArtworkBitmap
        } else {
            null
        }
        updateProviders(appContext, manager, snapshot, cached)

        val uri = snapshot.artworkUri ?: return
        if (uri == lastArtworkUri && lastArtworkBitmap != null) return

        scope.launch {
            val bitmap = fetchRoundedBitmap(appContext, uri)
            if (bitmap != null) {
                lastArtworkUri = uri
                lastArtworkBitmap = bitmap
                updateProviders(appContext, manager, snapshot, bitmap)
            }
        }
    }

    private fun updateProviders(
        context: Context,
        manager: AppWidgetManager,
        snapshot: WidgetSnapshot,
        artwork: Bitmap?,
    ) {
        updateOne(
            context = context,
            manager = manager,
            provider = VelocityMiniWidgetProvider::class.java,
            layoutRes = R.layout.widget_velocity_mini,
            snapshot = snapshot,
            artwork = artwork,
            hasSkipButtons = true,
            artCornerPx = 28f,
        )
        updateOne(
            context = context,
            manager = manager,
            provider = VelocityCardWidgetProvider::class.java,
            layoutRes = R.layout.widget_velocity_card,
            snapshot = snapshot,
            artwork = artwork,
            hasSkipButtons = true,
            artCornerPx = 36f,
        )
        updateOne(
            context = context,
            manager = manager,
            provider = VelocitySquareWidgetProvider::class.java,
            layoutRes = R.layout.widget_velocity_square,
            snapshot = snapshot,
            artwork = artwork,
            hasSkipButtons = false,
            artCornerPx = 48f,
        )
        updateOne(
            context = context,
            manager = manager,
            provider = VelocityGlassWidgetProvider::class.java,
            layoutRes = R.layout.widget_velocity_glass,
            snapshot = snapshot,
            artwork = artwork,
            hasSkipButtons = true,
            artCornerPx = 28f,
        )
        updateOne(
            context = context,
            manager = manager,
            provider = VelocityNowPlayingWidgetProvider::class.java,
            layoutRes = R.layout.widget_velocity_now_playing,
            snapshot = snapshot,
            artwork = artwork,
            hasSkipButtons = true,
            artCornerPx = 32f,
            hasStatusText = true,
        )
    }

    private fun updateOne(
        context: Context,
        manager: AppWidgetManager,
        provider: Class<*>,
        layoutRes: Int,
        snapshot: WidgetSnapshot,
        artwork: Bitmap?,
        hasSkipButtons: Boolean,
        artCornerPx: Float,
        hasStatusText: Boolean = false,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, provider))
        if (ids.isEmpty()) return

        val views = RemoteViews(context.packageName, layoutRes)
        views.setTextViewText(R.id.widget_title, snapshot.title)
        views.setTextViewText(R.id.widget_artist, snapshot.artist)
        if (hasStatusText) {
            views.setTextViewText(
                R.id.widget_status,
                context.getString(
                    if (snapshot.isPlaying) {
                        R.string.widget_status_playing
                    } else {
                        R.string.widget_status_paused
                    },
                ),
            )
        }
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setContentDescription(
            R.id.widget_play_pause,
            context.getString(
                if (snapshot.isPlaying) R.string.action_pause else R.string.action_play,
            ),
        )

        if (artwork != null) {
            views.setImageViewBitmap(R.id.widget_art, roundCorners(artwork, artCornerPx))
        } else {
            views.setImageViewResource(R.id.widget_art, R.drawable.widget_art_placeholder)
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        views.setOnClickPendingIntent(
            R.id.widget_play_pause,
            actionIntent(context, ACTION_PLAY_PAUSE, requestCode = 101),
        )
        if (hasSkipButtons) {
            views.setOnClickPendingIntent(
                R.id.widget_prev,
                actionIntent(context, ACTION_PREVIOUS, requestCode = 102),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                actionIntent(context, ACTION_NEXT, requestCode = 103),
            )
        }

        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, VelocityWidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private suspend fun fetchRoundedBitmap(context: Context, uri: String): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(320)
            .allowHardware(false)
            .build()
        val result = Coil.imageLoader(context).execute(request)
        if (result is SuccessResult) {
            result.drawable.toBitmap(width = 320, height = 320, config = Bitmap.Config.ARGB_8888)
        } else {
            null
        }
    }.getOrNull()

    private fun roundCorners(source: Bitmap, radiusPx: Float): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val rect = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        return output
    }

    private fun saveSnapshot(context: Context, snapshot: WidgetSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TITLE, snapshot.title)
            .putString(KEY_ARTIST, snapshot.artist)
            .putString(KEY_ARTWORK_URI, snapshot.artworkUri)
            .putBoolean(KEY_IS_PLAYING, snapshot.isPlaying)
            .apply()
    }

    private fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            title = prefs.getString(KEY_TITLE, null)
                ?: context.getString(R.string.widget_idle_title),
            artist = prefs.getString(KEY_ARTIST, null)
                ?: context.getString(R.string.widget_idle_artist),
            artworkUri = prefs.getString(KEY_ARTWORK_URI, null),
            isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
        )
    }
}
