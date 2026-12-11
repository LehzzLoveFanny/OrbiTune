package app.orbitune.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.RemoteViews
import app.orbitune.MainActivity
import app.orbitune.OrbiTuneApp
import app.orbitune.R
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.transform.RoundedCornersTransformation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OrbiTuneWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? OrbiTuneApp
        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                if (app != null && app.isInitialized) {
                    app.playbackManager.togglePlayPause()
                }
            }
            ACTION_NEXT -> {
                if (app != null && app.isInitialized) {
                    app.playbackManager.skipNext()
                }
            }
            ACTION_PREV -> {
                if (app != null && app.isInitialized) {
                    app.playbackManager.skipPrevious()
                }
            }
            ACTION_FAVORITE -> {
                if (app != null && app.isInitialized) {
                    app.playbackManager.toggleCurrentFavorite()
                }
            }
            ACTION_REFRESH -> Unit
            else -> return
        }
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, OrbiTuneWidgetProvider::class.java))
        if (ids.isNotEmpty()) {
            updateWidgetsAsync(context, mgr, ids)
        }
    }

    private fun updateWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val app = context.applicationContext as? OrbiTuneApp
                val ps = app?.takeIf { it.isInitialized }?.playbackManager?.playerState?.value
                val track = ps?.currentTrack
                val isPlaying = ps?.isPlaying == true
                val isFavorite = track != null && app.isInitialized && app.playbackManager.isTrackFavorite(track.id)
                val lyricsState = app?.takeIf { it.isInitialized }?.playbackManager?.lyricsState?.value
                val activeLyric = lyricsState?.lines
                    ?.getOrNull(lyricsState.activeLineIndex)
                    ?.takeIf { !it.isInstrumental && it.text.isNotBlank() }
                    ?.text

                val artworkBitmap: Bitmap? = if (track != null && track.thumbnailUrl.isNotBlank()) {
                    loadRoundedArtwork(context, track.thumbnailUrl)
                } else {
                    null
                }

                for (widgetId in appWidgetIds) {
                    val views = buildRemoteViews(
                        context = context,
                        title = track?.title ?: context.getString(R.string.app_name),
                        artist = track?.artist ?: context.getString(R.string.widget_idle_subtitle),
                        lyricLine = activeLyric,
                        isPlaying = isPlaying,
                        isFavorite = isFavorite,
                        artwork = artworkBitmap,
                    )
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun loadRoundedArtwork(context: Context, url: String): Bitmap? {
        return runCatching {
            val loader = ImageLoader(context)
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(220, 220)
                .transformations(RoundedCornersTransformation(28f))
                .allowHardware(false)
                .build()
            val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
            (res.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
    }

    private fun buildRemoteViews(
        context: Context,
        title: String,
        artist: String,
        lyricLine: String?,
        isPlaying: Boolean,
        isFavorite: Boolean,
        artwork: Bitmap?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.orbitune_widget)
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_artist, artist)
        if (!lyricLine.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_lyric, android.view.View.VISIBLE)
            views.setTextViewText(R.id.widget_lyric, "♪ $lyricLine")
        } else {
            views.setViewVisibility(R.id.widget_lyric, android.view.View.GONE)
        }
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (isPlaying) R.drawable.ic_island_pause else R.drawable.ic_island_play,
        )
        views.setImageViewResource(
            R.id.widget_favorite,
            if (isFavorite) R.drawable.ic_notif_favorite else R.drawable.ic_notif_favorite_border,
        )
        if (artwork != null) {
            views.setImageViewBitmap(R.id.widget_artwork, artwork)
        } else {
            views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_stat_orbitune)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_artwork, openAppIntent)

        views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(context, ACTION_PREV, 11))
        views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 12))
        views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(context, ACTION_NEXT, 13))
        views.setOnClickPendingIntent(R.id.widget_favorite, actionPendingIntent(context, ACTION_FAVORITE, 14))

        return views
    }

    private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, OrbiTuneWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.orbitune.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "app.orbitune.widget.ACTION_NEXT"
        const val ACTION_PREV = "app.orbitune.widget.ACTION_PREV"
        const val ACTION_FAVORITE = "app.orbitune.widget.ACTION_FAVORITE"
        const val ACTION_REFRESH = "app.orbitune.widget.ACTION_REFRESH"

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestUpdate(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, OrbiTuneWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val intent = Intent(context, OrbiTuneWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
