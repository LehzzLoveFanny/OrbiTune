package app.orbitune.ui.screens.account

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.RecapUiState
import app.orbitune.data.model.Track
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.loadBitmapForCard
import app.orbitune.ui.components.shareBitmapAsPng
import app.orbitune.ui.screens.settings.SettingsSubpageHeader
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecapScreen(
    recap: RecapUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track) -> Unit,
    onResetStats: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showResetConfirm by remember { mutableStateOf(false) }
    var isSharingCard by remember { mutableStateOf(false) }
    var isSharingPassport by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val formattedTime = remember(recap.totalListeningMs, s) {
        formatListeningDuration(recap.totalListeningMs, s)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("recap_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.recapTitle,
                subtitle = s.recapSubtitle,
                onBack = onBack,
            )
        }

        if (recap.totalPlays == 0 && recap.totalListeningMs == 0L) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = s.recapEmpty,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Action Buttons (Share Recap Card & Reset)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        if (isSharingCard) return@Button
                        isSharingCard = true
                        scope.launch {
                            val ok = exportAndShareRecapCard(context, recap, s)
                            isSharingCard = false
                            if (!ok) {
                                Toast.makeText(context, s.cardExportFailed, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = !isSharingCard,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("recap_share_card_button"),
                ) {
                    if (isSharingCard) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.recapShareCard, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("recap_reset_button"),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = s.recapResetStats, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    if (isSharingPassport) return@OutlinedButton
                    isSharingPassport = true
                    scope.launch {
                        val ok = exportAndSharePassportCard(context, recap, s)
                        isSharingPassport = false
                        if (!ok) {
                            Toast.makeText(context, s.cardExportFailed, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = !isSharingPassport,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recap_passport_button"),
            ) {
                if (isSharingPassport) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.recapPassportAction)
            }
        }

        // 2x2 Summary Stat Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RecapStatTile(
                        icon = Icons.Filled.Schedule,
                        iconTint = Color(0xFF5A9DF8),
                        label = s.recapListeningTime,
                        value = formattedTime,
                        modifier = Modifier.weight(1f),
                    )
                    RecapStatTile(
                        icon = Icons.Filled.PlayArrow,
                        iconTint = Color(0xFF34C759),
                        label = s.recapTotalPlays,
                        value = recap.totalPlays.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RecapStatTile(
                        icon = Icons.Filled.MusicNote,
                        iconTint = Color(0xFFBF5AF2),
                        label = s.recapUniqueTracks,
                        value = recap.uniqueTracks.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    RecapStatTile(
                        icon = Icons.Filled.LocalFireDepartment,
                        iconTint = Color(0xFFFF9F0A),
                        label = s.recapWeeklyActivity,
                        value = formatLocalized(s.recapStreakDaysFmt, recap.activeDaysStreak),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 7-Day Weekly Activity Chart
        if (recap.weeklyBreakdown.isNotEmpty()) {
            item {
                val maxDayMs = recap.weeklyBreakdown.maxOfOrNull { it.totalMs }?.coerceAtLeast(60_000L) ?: 60_000L
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = s.recapWeeklyActivity,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            recap.weeklyBreakdown.forEach { day ->
                                val rawFraction = (day.totalMs.toFloat() / maxDayMs.toFloat()).coerceIn(0f, 1f)
                                val animFraction by animateFloatAsState(
                                    targetValue = if (day.totalMs > 0L) rawFraction.coerceAtLeast(0.10f) else 0.04f,
                                    animationSpec = tween(durationMillis = 550),
                                    label = "bar_${day.dayKey}",
                                )
                                val mins = (day.totalMs / 60_000L).toInt()
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    if (mins > 0) {
                                        Text(
                                            text = "$mins",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .weight(1f),
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(animFraction)
                                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                                .background(
                                                    if (day.totalMs > 0L) {
                                                        Brush.verticalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.55f)))
                                                    } else {
                                                        Brush.verticalGradient(listOf(colors.divider, colors.divider))
                                                    },
                                                ),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = day.label.take(3),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Songs Section
        if (recap.topTracks.isNotEmpty()) {
            item {
                Text(
                    text = s.recapTopSongs,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            itemsIndexed(recap.topTracks, key = { _, item -> "top_tr_${item.trackId}" }) { idx, item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            onPlayTrack(
                                Track(
                                    id = item.trackId,
                                    title = item.title,
                                    artist = item.artist,
                                    thumbnailUrl = item.thumbnailUrl,
                                ),
                            )
                        }
                        .testTag("recap_top_song_$idx"),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (idx < 3) colors.accent else colors.textSecondary,
                            modifier = Modifier.width(26.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = colors.accent)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatLocalized(s.playsShortFmt, item.playCount),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                            )
                            Text(
                                text = formatListeningDuration(item.totalMs, s),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Top Artists Section
        if (recap.topArtists.isNotEmpty()) {
            item {
                Text(
                    text = s.recapTopArtists,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            itemsIndexed(recap.topArtists, key = { idx, item -> "top_art_${idx}_${item.artist}" }) { idx, item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.divider, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (idx < 3) colors.accent else colors.textSecondary,
                            modifier = Modifier.width(26.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.artist,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accent)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatListeningDuration(item.totalMs, s),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                        )
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(s.recapResetStats) },
            text = { Text(s.recapSubtitle) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetStats()
                    },
                ) {
                    Text(s.clear, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(s.cancel)
                }
            },
        )
    }
}

@Composable
private fun RecapStatTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        modifier = modifier.border(1.dp, colors.divider, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatListeningDuration(ms: Long, s: AppStrings): String {
    val totalMinutes = (ms / 60_000L).toInt().coerceAtLeast(0)
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) {
        formatLocalized(s.hoursMinutesFmt, hours, mins)
    } else {
        "$mins ${s.minutesShortLabel}"
    }
}

private suspend fun exportAndShareRecapCard(
    context: Context,
    recap: RecapUiState,
    s: AppStrings,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val topTrack = recap.topTracks.firstOrNull()
        val coverBitmap = topTrack?.thumbnailUrl?.let { loadBitmapForCard(context, it) }

        val w = 1080
        val h = 1380
        val pad = 84f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF141B2D.toInt(), 0xFF1E3A5F.toInt(), 0xFF0E131F.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(android.graphics.Color.WHITE, 185)
            textSize = 34f
        }
        canvas.drawText(s.recapTitle, pad, pad + 56f, headerPaint)
        canvas.drawText(
            "${formatListeningDuration(recap.totalListeningMs, s)} • ${formatLocalized(s.playsShortFmt, recap.totalPlays)}",
            pad,
            pad + 110f,
            subPaint,
        )

        var y = pad + 170f
        if (coverBitmap != null) {
            val artSize = 260f
            val artRect = RectF(pad, y, pad + artSize, y + artSize)
            val save = canvas.save()
            val clip = Path().apply { addRoundRect(artRect, 36f, 36f, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(coverBitmap, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(save)

            val trackTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaX = pad + artSize + 36f
            canvas.drawText("#1 ${topTrack.title.take(24)}", metaX, y + 115f, trackTitlePaint)
            canvas.drawText(topTrack.artist.take(28), metaX, y + 170f, subPaint)
            y += artSize + 72f
        } else {
            y += 28f
        }

        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(android.graphics.Color.WHITE, 175)
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        if (recap.topTracks.isNotEmpty()) {
            canvas.drawText(s.recapTopSongs.uppercase(), pad, y, sectionPaint)
            y += 54f
            recap.topTracks.take(4).forEachIndexed { idx, track ->
                canvas.drawText("${idx + 1}. ${track.title.take(30)}", pad, y, itemPaint)
                y += 42f
                canvas.drawText("${track.artist.take(32)} • ${formatLocalized(s.playsShortFmt, track.playCount)}", pad + 42f, y, subPaint)
                y += 66f
            }
        }

        if (recap.topArtists.isNotEmpty()) {
            y += 24f
            canvas.drawText(s.recapTopArtists.uppercase(), pad, y, sectionPaint)
            y += 54f
            recap.topArtists.take(3).forEachIndexed { idx, artist ->
                canvas.drawText("${idx + 1}. ${artist.artist.take(28)}", pad, y, itemPaint)
                y += 58f
            }
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(android.graphics.Color.WHITE, 145)
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("OrbiTune", pad, h - 64f, brandPaint)

        shareBitmapAsPng(
            context = context,
            bitmap = bmp,
            filePrefix = "orbitune_recap_${System.currentTimeMillis()}",
            chooserTitle = s.recapShareCard,
        )
    }.getOrDefault(false)
}

private suspend fun exportAndSharePassportCard(
    context: Context,
    recap: RecapUiState,
    s: AppStrings,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val topTrack = recap.topTracks.firstOrNull()
        val coverBitmap = topTrack?.thumbnailUrl?.let { loadBitmapForCard(context, it) }

        val w = 1080
        val h = 1480
        val pad = 76f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF0A0C12.toInt(), 0xFF1A1F2B.toInt(), 0xFF08090D.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Metallic silver passport border frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0x55D9E2EC
        }
        canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 42f, 42f, borderPaint)

        val stampPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8C4D4.toInt()
            textSize = 26f
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA5B2C2.toInt()
            textSize = 30f
        }

        canvas.drawText(s.recapPassportTitle, pad, pad + 34f, stampPaint)
        canvas.drawText(s.recapPassportSubtitle, pad, pad + 92f, titlePaint)
        canvas.drawText(
            "${formatListeningDuration(recap.totalListeningMs, s)}  •  ${formatLocalized(s.recapStreakDaysFmt, recap.activeDaysStreak)}",
            pad,
            pad + 142f,
            subPaint,
        )

        var y = pad + 204f
        if (coverBitmap != null) {
            val artSize = 300f
            val artRect = RectF(pad, y, pad + artSize, y + artSize)
            val save = canvas.save()
            val clip = Path().apply { addRoundRect(artRect, 34f, 34f, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(coverBitmap, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(save)
            canvas.drawRoundRect(artRect, 34f, 34f, borderPaint)

            val metaX = pad + artSize + 38f
            canvas.drawText("SIGNATURE TRACK", metaX, y + 70f, stampPaint)
            canvas.drawText(topTrack.title.take(20), metaX, y + 132f, titlePaint)
            canvas.drawText(topTrack.artist.take(24), metaX, y + 184f, subPaint)
            canvas.drawText(formatLocalized(s.playsShortFmt, topTrack.playCount), metaX, y + 236f, stampPaint)
            y += artSize + 72f
        } else {
            y += 28f
        }

        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        if (recap.topArtists.isNotEmpty()) {
            canvas.drawText("TOP ARTISTS", pad, y, stampPaint)
            y += 48f
            recap.topArtists.take(3).forEachIndexed { idx, art ->
                canvas.drawText("0${idx + 1}  ${art.artist.take(28)}", pad, y, itemPaint)
                y += 54f
            }
            y += 32f
        }

        if (recap.topTracks.isNotEmpty()) {
            canvas.drawText("TOP ROTATION", pad, y, stampPaint)
            y += 48f
            recap.topTracks.take(3).forEachIndexed { idx, tr ->
                canvas.drawText("0${idx + 1}  ${tr.title.take(28)} — ${tr.artist.take(18)}", pad, y, itemPaint)
                y += 54f
            }
        }

        // Bottom MRZ passport stripe
        val mrzPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88D9E2EC.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText("ORB<<TUNE<<LISTENER<<PLAYS${recap.totalPlays}<<TRACKS${recap.uniqueTracks}<<<<", pad, h - 102f, mrzPaint)
        canvas.drawText("ORBITUNE AUDIO PASSPORT // VERIFIED", pad, h - 66f, stampPaint)

        shareBitmapAsPng(
            context = context,
            bitmap = bmp,
            filePrefix = "orbitune_passport_${System.currentTimeMillis()}",
            chooserTitle = s.recapPassportAction,
        )
    }.getOrDefault(false)
}

