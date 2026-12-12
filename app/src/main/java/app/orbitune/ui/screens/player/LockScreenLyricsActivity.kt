package app.orbitune.ui.screens.player

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.orbitune.OrbiTuneApp
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.components.MinimalTransportRow
import app.orbitune.ui.components.OrbiTuneInstrumentalLogoMark
import app.orbitune.ui.components.StyledPlayerSeekBar
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.formatRemainingMillis
import app.orbitune.ui.theme.OrbiTuneTheme
import app.orbitune.ui.theme.PlayerFontManager
import coil.compose.AsyncImage

class LockScreenLyricsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }

        val transparent = Color.Transparent.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(transparent),
            navigationBarStyle = SystemBarStyle.dark(transparent),
        )

        setContent {
            val app = application as OrbiTuneApp
            if (!app.isInitialized) {
                finish()
                return@setContent
            }
            val strings by app.currentStrings.collectAsStateWithLifecycle()
            val playerState by app.playbackManager.playerState.collectAsStateWithLifecycle()
            val lyricsState by app.playbackManager.lyricsState.collectAsStateWithLifecycle()
            val nowPlayingConfig by app.prefs.nowPlayingConfig.collectAsStateWithLifecycle(initialValue = NowPlayingConfig())
            val spectrumBands by app.spectrumAudioProcessor.spectrumFlow.collectAsStateWithLifecycle()
            val favoriteIds by app.playbackManager.favoriteIds.collectAsStateWithLifecycle()

            OrbiTuneTheme(themeMode = AppThemeMode.AMOLED) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    LockScreenLyricsContent(
                        playerState = playerState,
                        lyricsState = lyricsState,
                        nowPlayingConfig = nowPlayingConfig,
                        spectrumBands = spectrumBands,
                        isFavorite = playerState.currentTrack?.id?.let { it in favoriteIds } == true,
                        onToggleFavorite = { app.playbackManager.toggleCurrentFavorite() },
                        onSeekTo = { app.playbackManager.seekTo(it) },
                        onToggleShuffle = { app.playbackManager.toggleShuffle() },
                        onSkipPrevious = { app.playbackManager.skipPrevious() },
                        onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                        onSkipNext = { app.playbackManager.skipNext() },
                        onCycleRepeat = { app.playbackManager.cycleRepeat() },
                        onClose = { finish() },
                    )
                }
            }
        }
    }
}

@Composable
private fun LockScreenLyricsContent(
    playerState: app.orbitune.playback.PlayerUiState,
    lyricsState: app.orbitune.data.model.LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onClose: () -> Unit,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val track = playerState.currentTrack

    val resolvedFont = remember(
        nowPlayingConfig.fontPreset,
        nowPlayingConfig.fontWeightLevel,
        nowPlayingConfig.customFontPath,
    ) {
        PlayerFontManager.resolveFont(context, nowPlayingConfig)
    }

    val c1 by animateColorAsState(playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) }, tween(600), label = "ls_c1")
    val c2 by animateColorAsState(playerState.gradientColors.getOrElse(1) { Color(0xFF3E6CA6) }, tween(600), label = "ls_c2")
    val c3 by animateColorAsState(playerState.gradientColors.getOrElse(2) { Color(0xFF0A0D14) }, tween(600), label = "ls_c3")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c1, c3, Color(0xFF06080E))))
            .testTag("lock_screen_lyrics_root"),
    ) {
        if (!track?.thumbnailUrl.isNullOrBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(32.dp) else Modifier
            AsyncImage(
                model = track!!.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
                    .alpha(0.32f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    OrbiTuneInstrumentalLogoMark(
                        fillFraction = 1f,
                        tint = Color.White,
                        isAnimating = playerState.isPlaying,
                        size = 24.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = s.lockScreenModeBadge,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable(onClick = onClose)
                        .testTag("lock_screen_close_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = s.close, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(s.close, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Track Info Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!track?.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track!!.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: s.appInfoTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track?.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = s.likeSongCd,
                        tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Synced Lyrics Stage
            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = resolvedFont.fontFamily,
                fontWeight = resolvedFont.fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = c3,
                onSeekTo = onSeekTo,
                compactMode = false,
                bottomInsetPadding = 16.dp,
                isLightBackdrop = false,
                lyricTextScale = nowPlayingConfig.lyricTextScale,
                renderEngine = nowPlayingConfig.lyricsRenderEngine,
                playbackPositionMs = playerState.positionMs,
                lyricsSyncOffsetMs = nowPlayingConfig.lyricsSyncOffsetMs,
                isPlaying = playerState.isPlaying,
                playbackSpeed = playerState.playbackSpeed,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            Spacer(modifier = Modifier.height(8.dp))

            val dur = playerState.durationMs.coerceAtLeast(1L)
            val pos = playerState.positionMs.coerceIn(0L, dur)
            StyledPlayerSeekBar(
                style = nowPlayingConfig.seekBarStyle,
                positionMs = pos,
                durationMs = dur,
                isPlaying = playerState.isPlaying,
                spectrumBands = spectrumBands,
                accentColor = c2,
                inkColor = Color.White,
                onSeekTo = onSeekTo,
                barHeight = 26.dp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatMillis(pos), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                Text(formatRemainingMillis(pos, dur), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            }

            Spacer(modifier = Modifier.height(8.dp))

            MinimalTransportRow(
                playerState = playerState,
                inkColor = Color.White,
                accentColor = c2,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
            )
        }
    }
}
