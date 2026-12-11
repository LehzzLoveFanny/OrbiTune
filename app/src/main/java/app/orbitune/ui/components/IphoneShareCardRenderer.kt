package app.orbitune.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.Track
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class IphoneCardVersion {
    V1,
    V2,
}

enum class IphoneCardBgMode {
    SOLID_COLOR,
    BLURRED_COVER,
}

data class ShareSolidSwatch(
    val id: String,
    val color: Color,
    val outerGlow: Color,
)

val IphoneCardSolidSwatches: List<ShareSolidSwatch> = listOf(
    ShareSolidSwatch("stone", Color(0xFF686567), Color(0xFFDAD5D2)),
    ShareSolidSwatch("obsidian", Color(0xFF101520), Color(0xFF28354C)),
    ShareSolidSwatch("midnight", Color(0xFF162844), Color(0xFF3E6396)),
    ShareSolidSwatch("slate", Color(0xFF384252), Color(0xFF9FB0C8)),
    ShareSolidSwatch("forest", Color(0xFF1A3128), Color(0xFF4F7A68)),
    ShareSolidSwatch("espresso", Color(0xFF4B3730), Color(0xFFB5968A)),
    ShareSolidSwatch("burgundy", Color(0xFF4A1F2B), Color(0xFFA75A6E)),
    ShareSolidSwatch("pearl", Color(0xFFECEFF4), Color(0xFFC8D2E1)),
)

@Composable
fun IphoneSongShareCardStudio(
    track: Track,
    positionMs: Long,
    durationMs: Long,
    version: IphoneCardVersion,
    bgMode: IphoneCardBgMode,
    selectedSwatch: ShareSolidSwatch,
    onVersionChange: (IphoneCardVersion) -> Unit,
    onBgModeChange: (IphoneCardBgMode) -> Unit,
    onSwatchChange: (ShareSolidSwatch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var blurredPreviewBmp by remember(track.thumbnailUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(track.thumbnailUrl, bgMode) {
        if (bgMode == IphoneCardBgMode.BLURRED_COVER && track.thumbnailUrl.isNotBlank() && blurredPreviewBmp == null) {
            blurredPreviewBmp = withContext(Dispatchers.IO) {
                loadBitmapForCard(context, track.thumbnailUrl)?.let { fastStackBlur(it, 26) }
            }
        }
    }

    val safeDuration = durationMs.coerceAtLeast(180_000L)
    val safePosition = positionMs.coerceIn(0L, safeDuration)
    val progressFrac = (safePosition.toFloat() / safeDuration.toFloat()).coerceIn(0.08f, 0.92f)
    val elapsedLabel = formatMillis(safePosition)
    val remainingLabel = formatRemainingMillis(safePosition, safeDuration)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Version switcher: iPhone v1 / iPhone v2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IphoneCardVersion.entries.forEach { ver ->
                val active = ver == version
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (active) 1.4.dp else 0.9.dp,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onVersionChange(ver) }
                        .testTag("iphone_card_version_${ver.name.lowercase()}"),
                ) {
                    Text(
                        text = if (ver == IphoneCardVersion.V1) s.sharePhoneV1 else s.sharePhoneV2,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Background mode switcher: Solid Color / Blurred Cover
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IphoneCardBgMode.entries.forEach { mode ->
                val active = mode == bgMode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (active) 1.3.dp else 0.9.dp,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onBgModeChange(mode) }
                        .testTag("iphone_card_bg_${mode.name.lowercase()}"),
                ) {
                    Text(
                        text = if (mode == IphoneCardBgMode.SOLID_COLOR) s.shareBgSolid else s.shareBgBlurCover,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // Solid Color Palette Row (when Solid Color mode is active)
        if (bgMode == IphoneCardBgMode.SOLID_COLOR) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IphoneCardSolidSwatches.forEach { swatch ->
                    val selected = swatch.id == selectedSwatch.id
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch.color)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f),
                                shape = CircleShape,
                            )
                            .clickable { onSwatchChange(swatch) }
                            .testTag("iphone_swatch_${swatch.id}"),
                    )
                }
            }
        }

        // Live iPhone Card Preview
        IphoneSongShareCardPreview(
            track = track,
            version = version,
            bgMode = bgMode,
            swatch = selectedSwatch,
            blurredBitmap = blurredPreviewBmp,
            progressFrac = progressFrac,
            elapsedLabel = elapsedLabel,
            remainingLabel = remainingLabel,
        )
    }
}

@Composable
private fun IphoneSongShareCardPreview(
    track: Track,
    version: IphoneCardVersion,
    bgMode: IphoneCardBgMode,
    swatch: ShareSolidSwatch,
    blurredBitmap: Bitmap?,
    progressFrac: Float,
    elapsedLabel: String,
    remainingLabel: String,
) {
    val isLightSolid = bgMode == IphoneCardBgMode.SOLID_COLOR &&
        ColorUtils.calculateLuminance(swatch.color.toArgb()) > 0.46
    val cardInk = if (isLightSolid) Color(0xFF141820) else Color.White
    val cardSubInk = cardInk.copy(alpha = 0.68f)
    val trackBg = cardInk.copy(alpha = 0.24f)
    val trackFill = cardInk.copy(alpha = 0.90f)

    // Outer ambient frame like Instagram Story canvas around floating iPhone card
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (bgMode == IphoneCardBgMode.BLURRED_COVER) {
                    Brush.verticalGradient(listOf(Color(0xFF1C2738), Color(0xFF0B0F18)))
                } else {
                    Brush.verticalGradient(listOf(swatch.outerGlow, swatch.outerGlow.copy(alpha = 0.85f)))
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bgMode == IphoneCardBgMode.BLURRED_COVER && blurredBitmap != null) {
            Image(
                bitmap = blurredBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(26.dp) else Modifier),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.22f)),
            )
        }

        // Inner Floating iPhone Player Card
        Box(
            modifier = Modifier
                .widthIn(max = 248.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .then(
                    if (bgMode == IphoneCardBgMode.BLURRED_COVER) {
                        Modifier.background(Color(0xB811151E))
                    } else {
                        Modifier.background(swatch.color)
                    },
                )
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = if (isLightSolid) 0.55f else 0.16f),
                    shape = RoundedCornerShape(24.dp),
                ),
        ) {
            if (bgMode == IphoneCardBgMode.BLURRED_COVER && blurredBitmap != null) {
                Image(
                    bitmap = blurredBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.24f),
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.58f),
                                ),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                // Square Cover Artwork
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardInk.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (track.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = track.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = cardInk.copy(alpha = 0.55f),
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (version == IphoneCardVersion.V1) {
                    // iPhone v1 layout (matches Photo 3 & Photo 1)
                    Text(
                        text = "iPhone",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = cardSubInk,
                    )
                    Text(
                        text = track.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontSize = 14.sp,
                        color = cardSubInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Inline elapsed [bar] -remaining
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(elapsedLabel, fontSize = 10.sp, color = cardSubInk)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(trackBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFrac)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(trackFill),
                            )
                        }
                        Text(remainingLabel, fontSize = 10.sp, color = cardSubInk)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    // Centered << || >> + AirPlay right
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.FastRewind, contentDescription = null, tint = cardInk, modifier = Modifier.size(26.dp))
                            Icon(Icons.Filled.Pause, contentDescription = null, tint = cardInk, modifier = Modifier.size(30.dp))
                            Icon(Icons.Filled.FastForward, contentDescription = null, tint = cardInk, modifier = Modifier.size(26.dp))
                        }
                        Icon(
                            imageVector = Icons.Filled.Cast,
                            contentDescription = null,
                            tint = cardSubInk,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    IphoneStaticVolumeRow(cardInk = cardInk, trackBg = trackBg, trackFill = trackFill, fill = 0.72f)
                } else {
                    // iPhone v2 layout (matches Photo 2)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = cardInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                fontSize = 13.sp,
                                color = cardSubInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Canvas(modifier = Modifier.size(width = 24.dp, height = 16.dp)) {
                            val heights = floatArrayOf(0.32f, 0.58f, 0.95f, 0.72f, 0.48f, 0.28f)
                            val bw = 2.4.dp.toPx()
                            val gap = (size.width - bw * heights.size) / (heights.size - 1)
                            heights.forEachIndexed { idx, frac ->
                                val h = size.height * frac
                                drawRoundRect(
                                    color = cardSubInk,
                                    topLeft = Offset(idx * (bw + gap), (size.height - h) / 2f),
                                    size = Size(bw, h),
                                    cornerRadius = CornerRadius(bw / 2f, bw / 2f),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    // Full-width progress bar above timestamps
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(trackBg),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(trackFill),
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(elapsedLabel, fontSize = 10.sp, color = cardSubInk)
                        Text(remainingLabel, fontSize = 10.sp, color = cardSubInk)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.FastRewind, contentDescription = null, tint = cardInk, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(24.dp))
                        Icon(Icons.Filled.Pause, contentDescription = null, tint = cardInk, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.width(24.dp))
                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = cardInk, modifier = Modifier.size(26.dp))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    IphoneStaticVolumeRow(cardInk = cardInk, trackBg = trackBg, trackFill = trackFill, fill = 0.42f)
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = cardInk.copy(alpha = 0.14f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.Cast, contentDescription = null, tint = cardInk, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "iPhone",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = cardInk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IphoneStaticVolumeRow(
    cardInk: Color,
    trackBg: Color,
    trackFill: Color,
    fill: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = null, tint = cardInk.copy(alpha = 0.56f), modifier = Modifier.size(14.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(CircleShape)
                .background(trackBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fill)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(trackFill),
            )
        }
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = cardInk.copy(alpha = 0.56f), modifier = Modifier.size(14.dp))
    }
}

suspend fun exportAndShareIphoneSongCard(
    context: Context,
    track: Track,
    positionMs: Long,
    durationMs: Long,
    version: IphoneCardVersion,
    bgMode: IphoneCardBgMode,
    swatch: ShareSolidSwatch,
    strings: AppStrings,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val coverBitmap = loadBitmapForCard(context, track.thumbnailUrl)
        val blurredBg = if (bgMode == IphoneCardBgMode.BLURRED_COVER && coverBitmap != null) {
            fastStackBlur(coverBitmap, 38)
        } else {
            null
        }

        val w = 1080
        val h = 1620
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val swatchInt = swatch.color.toArgb()
        val isLightSolid = bgMode == IphoneCardBgMode.SOLID_COLOR &&
            ColorUtils.calculateLuminance(swatchInt) > 0.46
        val cardInk = if (isLightSolid) android.graphics.Color.rgb(20, 24, 32) else android.graphics.Color.WHITE
        val cardSubInk = ColorUtils.setAlphaComponent(cardInk, 175)
        val trackBg = ColorUtils.setAlphaComponent(cardInk, 60)
        val trackFill = ColorUtils.setAlphaComponent(cardInk, 232)

        // 1. Outer Canvas Backdrop (Story aesthetic around the floating iPhone widget)
        if (blurredBg != null) {
            val scale = max(w.toFloat() / blurredBg.width, h.toFloat() / blurredBg.height)
            val dw = blurredBg.width * scale
            val dh = blurredBg.height * scale
            val dst = RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
            canvas.drawBitmap(blurredBg, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawColor(android.graphics.Color.argb(68, 0, 0, 0))
        } else {
            val outerGlowInt = swatch.outerGlow.toArgb()
            val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(outerGlowInt, ColorUtils.blendARGB(outerGlowInt, swatchInt, 0.25f), outerGlowInt),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), outerPaint)
        }

        // 2. Floating iPhone Card Frame
        val cardMarginX = 96f
        val cardWidth = w - cardMarginX * 2f
        val cardHeight = if (version == IphoneCardVersion.V1) 1240f else 1280f
        val cardTop = (h - cardHeight) / 2f
        val cardRect = RectF(cardMarginX, cardTop, cardMarginX + cardWidth, cardTop + cardHeight)
        val cardRadius = 72f

        // Drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(72, 0, 0, 0)
        }
        val shadowRect = RectF(cardRect).apply { offset(0f, 16f) }
        canvas.drawRoundRect(shadowRect, cardRadius, cardRadius, shadowPaint)

        val saveCard = canvas.save()
        val cardClip = Path().apply { addRoundRect(cardRect, cardRadius, cardRadius, Path.Direction.CW) }
        canvas.clipPath(cardClip)

        if (bgMode == IphoneCardBgMode.BLURRED_COVER && blurredBg != null) {
            val scale = max(cardRect.width() / blurredBg.width, cardRect.height() / blurredBg.height)
            val dw = blurredBg.width * scale
            val dh = blurredBg.height * scale
            val dst = RectF(
                cardRect.centerX() - dw / 2f,
                cardRect.centerY() - dh / 2f,
                cardRect.centerX() + dw / 2f,
                cardRect.centerY() + dh / 2f,
            )
            canvas.drawBitmap(blurredBg, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, cardRect.top, 0f, cardRect.bottom,
                    intArrayOf(
                        android.graphics.Color.argb(64, 0, 0, 0),
                        android.graphics.Color.argb(118, 0, 0, 0),
                        android.graphics.Color.argb(158, 0, 0, 0),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(cardRect, scrim)
        } else {
            val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = swatchInt }
            canvas.drawRect(cardRect, solidPaint)
        }

        canvas.restoreToCount(saveCard)

        // Subtle glass rim border
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = android.graphics.Color.argb(if (isLightSolid) 140 else 44, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, rimPaint)

        // 3. Artwork inside card
        val innerPad = 56f
        val artSide = cardWidth - innerPad * 2f
        val artRect = RectF(
            cardRect.left + innerPad,
            cardRect.top + innerPad,
            cardRect.left + innerPad + artSide,
            cardRect.top + innerPad + artSide,
        )
        val saveArt = canvas.save()
        val artPath = Path().apply { addRoundRect(artRect, 40f, 40f, Path.Direction.CW) }
        canvas.clipPath(artPath)
        if (coverBitmap != null) {
            val s = max(artRect.width() / coverBitmap.width, artRect.height() / coverBitmap.height)
            val dw = coverBitmap.width * s
            val dh = coverBitmap.height * s
            val dst = RectF(
                artRect.centerX() - dw / 2f,
                artRect.centerY() - dh / 2f,
                artRect.centerX() + dw / 2f,
                artRect.centerY() + dh / 2f,
            )
            canvas.drawBitmap(coverBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(cardInk, 34) }
            canvas.drawRect(artRect, ph)
        }
        canvas.restoreToCount(saveArt)

        // Shared paints
        val safeDur = durationMs.coerceAtLeast(180_000L)
        val safePos = positionMs.coerceIn(0L, safeDur)
        val progressFrac = (safePos.toFloat() / safeDur.toFloat()).coerceIn(0.08f, 0.92f)
        val elapsedStr = formatMillis(safePos)
        val remainStr = formatRemainingMillis(safePos, safeDur)

        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardInk
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardSubInk
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val contentLeft = cardRect.left + innerPad
        val contentRight = cardRect.right - innerPad
        val contentW = contentRight - contentLeft

        var y = artRect.bottom + 54f
        if (version == IphoneCardVersion.V1) {
            subPaint.textSize = 28f
            canvas.drawText("iPhone", contentLeft, y, subPaint)
            y += 46f

            boldPaint.textSize = 44f
            val titleClip = TextUtils.ellipsize(track.title, boldPaint, contentW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(titleClip, contentLeft, y, boldPaint)
            y += 46f

            subPaint.textSize = 36f
            val artistClip = TextUtils.ellipsize(track.artist, subPaint, contentW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(artistClip, contentLeft, y, subPaint)
            y += 58f

            // Inline elapsed [bar] -remaining
            subPaint.textSize = 25f
            val ew = subPaint.measureText(elapsedStr)
            val rw = subPaint.measureText(remainStr)
            canvas.drawText(elapsedStr, contentLeft, y + 8f, subPaint)
            canvas.drawText(remainStr, contentRight - rw, y + 8f, subPaint)
            val barL = contentLeft + ew + 22f
            val barR = contentRight - rw - 22f
            val barH = 12f
            paint.color = trackBg
            canvas.drawRoundRect(RectF(barL, y - barH / 2f, barR, y + barH / 2f), barH / 2f, barH / 2f, paint)
            paint.color = trackFill
            canvas.drawRoundRect(
                RectF(barL, y - barH / 2f, barL + (barR - barL) * progressFrac, y + barH / 2f),
                barH / 2f,
                barH / 2f,
                paint,
            )

            // Transport << || >> + AirPlay right
            y += 94f
            drawCanvasTransport(canvas, cardRect.centerX(), y, cardInk, iconScale = 1f)
            drawAirplayGlyph(canvas, contentRight - 28f, y, 24f, cardSubInk)

            // Bottom Volume Row
            y += 92f
            drawCanvasVolumeBar(canvas, contentLeft, contentRight, y, cardSubInk, trackBg, trackFill, 0.72f)
        } else {
            // iPhone v2 layout
            boldPaint.textSize = 42f
            val metaW = contentW - 88f
            val titleClip = TextUtils.ellipsize(track.title, boldPaint, metaW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(titleClip, contentLeft, y, boldPaint)
            subPaint.textSize = 34f
            val artistClip = TextUtils.ellipsize(track.artist, subPaint, metaW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(artistClip, contentLeft, y + 42f, subPaint)

            // 6-bar waveform glyph right
            val eqHeights = floatArrayOf(0.32f, 0.60f, 0.96f, 0.72f, 0.46f, 0.28f)
            val bw = 6f
            val eqGap = 7f
            val eqStartX = contentRight - (eqHeights.size * bw + (eqHeights.size - 1) * eqGap)
            val eqCy = y + 12f
            paint.color = cardSubInk
            eqHeights.forEachIndexed { idx, frac ->
                val bh = 40f * frac
                val bx = eqStartX + idx * (bw + eqGap)
                canvas.drawRoundRect(RectF(bx, eqCy - bh / 2f, bx + bw, eqCy + bh / 2f), bw / 2f, bw / 2f, paint)
            }

            // Full-width progress bar + timestamps below
            y += 88f
            val barH = 12f
            paint.color = trackBg
            canvas.drawRoundRect(RectF(contentLeft, y, contentRight, y + barH), barH / 2f, barH / 2f, paint)
            paint.color = trackFill
            canvas.drawRoundRect(
                RectF(contentLeft, y, contentLeft + contentW * progressFrac, y + barH),
                barH / 2f,
                barH / 2f,
                paint,
            )
            y += 42f
            subPaint.textSize = 26f
            canvas.drawText(elapsedStr, contentLeft, y, subPaint)
            val rw = subPaint.measureText(remainStr)
            canvas.drawText(remainStr, contentRight - rw, y, subPaint)

            // Centered transport
            y += 74f
            drawCanvasTransport(canvas, cardRect.centerX(), y, cardInk, iconScale = 1f)

            // Volume bar
            y += 82f
            drawCanvasVolumeBar(canvas, contentLeft, contentRight, y, cardSubInk, trackBg, trackFill, 0.42f)

            // Bottom centered pill: ((•)) iPhone
            y += 66f
            val pillW = 200f
            val pillH = 56f
            val pillRect = RectF(cardRect.centerX() - pillW / 2f, y - pillH / 2f, cardRect.centerX() + pillW / 2f, y + pillH / 2f)
            paint.color = ColorUtils.setAlphaComponent(cardInk, 38)
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, paint)
            drawAirplayGlyph(canvas, pillRect.left + 44f, y, 16f, cardInk)
            boldPaint.textSize = 28f
            canvas.drawText("iPhone", pillRect.left + 74f, y + 10f, boldPaint)
        }

        // Subtle OrbiTune stamp at bottom outer margin
        val stampPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(cardInk, 130)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("OrbiTune", w / 2f, h - 42f, stampPaint)

        shareBitmapAsPng(
            context = context,
            bitmap = bmp,
            filePrefix = "orbitune_iphone_${version.name.lowercase()}_${System.currentTimeMillis()}",
            chooserTitle = strings.shareSongCard,
        )
    }.getOrDefault(false)
}

private fun drawCanvasTransport(canvas: Canvas, cx: Float, cy: Float, color: Int, iconScale: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    // Pause bars ||
    val barW = 14f * iconScale
    val barH = 44f * iconScale
    val barGap = 11f * iconScale
    canvas.drawRoundRect(RectF(cx - barGap / 2f - barW, cy - barH / 2f, cx - barGap / 2f, cy + barH / 2f), 5f, 5f, p)
    canvas.drawRoundRect(RectF(cx + barGap / 2f, cy - barH / 2f, cx + barGap / 2f + barW, cy + barH / 2f), 5f, 5f, p)

    // Rewind << (left)
    val rewCx = cx - 132f * iconScale
    drawDoubleTriangle(canvas, rewCx, cy, 24f * iconScale, pointRight = false, p = p)
    // Forward >> (right)
    val fwdCx = cx + 132f * iconScale
    drawDoubleTriangle(canvas, fwdCx, cy, 24f * iconScale, pointRight = true, p = p)
}

private fun drawDoubleTriangle(canvas: Canvas, cx: Float, cy: Float, size: Float, pointRight: Boolean, p: Paint) {
    val halfH = size * 0.72f
    val path = Path()
    for (k in 0..1) {
        val off = if (pointRight) (k - 0.5f) * size * 0.88f else (0.5f - k) * size * 0.88f
        val xTip = if (pointRight) cx + off + size * 0.5f else cx + off - size * 0.5f
        val xBase = if (pointRight) cx + off - size * 0.45f else cx + off + size * 0.45f
        path.moveTo(xTip, cy)
        path.lineTo(xBase, cy - halfH)
        path.lineTo(xBase, cy + halfH)
        path.close()
    }
    canvas.drawPath(path, p)
}

private fun drawAirplayGlyph(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = (r * 0.16f).coerceAtLeast(2.5f)
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 145f, 250f, false, stroke)
    val r2 = r * 0.58f
    canvas.drawArc(RectF(cx - r2, cy - r2, cx + r2, cy + r2), 145f, 250f, false, stroke)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    val tri = Path().apply {
        moveTo(cx, cy + r * 0.25f)
        lineTo(cx - r * 0.42f, cy + r * 0.96f)
        lineTo(cx + r * 0.42f, cy + r * 0.96f)
        close()
    }
    canvas.drawPath(tri, fill)
}

private fun drawCanvasVolumeBar(
    canvas: Canvas,
    left: Float,
    right: Float,
    cy: Float,
    iconColor: Int,
    trackBg: Int,
    trackFill: Int,
    fraction: Float,
) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    // Low speaker glyph left
    p.color = iconColor
    canvas.drawRoundRect(RectF(left, cy - 8f, left + 10f, cy + 8f), 3f, 3f, p)
    val coneL = Path().apply {
        moveTo(left + 8f, cy - 8f)
        lineTo(left + 18f, cy - 15f)
        lineTo(left + 18f, cy + 15f)
        lineTo(left + 8f, cy + 8f)
        close()
    }
    canvas.drawPath(coneL, p)

    // High speaker glyph right
    val rStart = right - 26f
    canvas.drawRoundRect(RectF(rStart, cy - 8f, rStart + 10f, cy + 8f), 3f, 3f, p)
    val coneR = Path().apply {
        moveTo(rStart + 8f, cy - 8f)
        lineTo(rStart + 18f, cy - 15f)
        lineTo(rStart + 18f, cy + 15f)
        lineTo(rStart + 8f, cy + 8f)
        close()
    }
    canvas.drawPath(coneR, p)
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = iconColor
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawArc(RectF(rStart + 14f, cy - 12f, rStart + 26f, cy + 12f), -50f, 100f, false, arcPaint)

    val barL = left + 40f
    val barR = right - 44f
    val barH = 12f
    p.color = trackBg
    canvas.drawRoundRect(RectF(barL, cy - barH / 2f, barR, cy + barH / 2f), barH / 2f, barH / 2f, p)
    p.color = trackFill
    canvas.drawRoundRect(
        RectF(barL, cy - barH / 2f, barL + (barR - barL) * fraction.coerceIn(0f, 1f), cy + barH / 2f),
        barH / 2f,
        barH / 2f,
        p,
    )
}

/**
 * Pure Kotlin fast Stack Blur (O(W*H)) for crisp iPhone-style blurred cover backgrounds.
 */
fun fastStackBlur(source: Bitmap, radius: Int): Bitmap {
    val safeRadius = radius.coerceIn(2, 60)
    // Downscale first so blur is ultra-smooth & instant even on 4K art
    val targetSide = 280
    val scale = min(targetSide.toFloat() / source.width, targetSide.toFloat() / source.height).coerceAtMost(1f)
    val sw = max(32, (source.width * scale).toInt())
    val sh = max(32, (source.height * scale).toInt())
    val scaled = Bitmap.createScaledBitmap(source, sw, sh, true).copy(Bitmap.Config.ARGB_8888, true)

    val w = scaled.width
    val h = scaled.height
    val pix = IntArray(w * h)
    scaled.getPixels(pix, 0, w, 0, 0, w, h)

    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = safeRadius + safeRadius + 1
    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(max(w, h))

    var divSum = (div + 1) shr 1
    divSum *= divSum
    val dv = IntArray(256 * divSum) { it / divSum }

    val stack = Array(div) { IntArray(3) }
    val r1 = safeRadius + 1
    var yw = 0
    var yi = 0

    for (y in 0 until h) {
        var rSum = 0; var gSum = 0; var bSum = 0
        var rOutSum = 0; var gOutSum = 0; var bOutSum = 0
        var rInSum = 0; var gInSum = 0; var bInSum = 0
        for (i in -safeRadius..safeRadius) {
            val p = pix[yi + min(wm, max(i, 0))]
            val sir = stack[i + safeRadius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            val rbs = r1 - abs(i)
            rSum += sir[0] * rbs; gSum += sir[1] * rbs; bSum += sir[2] * rbs
            if (i > 0) {
                rInSum += sir[0]; gInSum += sir[1]; bInSum += sir[2]
            } else {
                rOutSum += sir[0]; gOutSum += sir[1]; bOutSum += sir[2]
            }
        }
        var stackPointer = safeRadius
        for (x in 0 until w) {
            r[yi] = dv[rSum]; g[yi] = dv[gSum]; b[yi] = dv[bSum]
            rSum -= rOutSum; gSum -= gOutSum; bSum -= bOutSum
            val stackStart = stackPointer - safeRadius + div
            val sir = stack[stackStart % div]
            rOutSum -= sir[0]; gOutSum -= sir[1]; bOutSum -= sir[2]
            if (y == 0) vmin[x] = min(x + safeRadius + 1, wm)
            val p = pix[yw + vmin[x]]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rInSum += sir[0]; gInSum += sir[1]; bInSum += sir[2]
            rSum += rInSum; gSum += gInSum; bSum += bInSum
            stackPointer = (stackPointer + 1) % div
            val sirNext = stack[stackPointer % div]
            rOutSum += sirNext[0]; gOutSum += sirNext[1]; bOutSum += sirNext[2]
            rInSum -= sirNext[0]; gInSum -= sirNext[1]; bInSum -= sirNext[2]
            yi++
        }
        yw += w
    }

    for (x in 0 until w) {
        var rSum = 0; var gSum = 0; var bSum = 0
        var rOutSum = 0; var gOutSum = 0; var bOutSum = 0
        var rInSum = 0; var gInSum = 0; var bInSum = 0
        var yp = -safeRadius * w
        for (i in -safeRadius..safeRadius) {
            yi = max(0, yp) + x
            val sir = stack[i + safeRadius]
            sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
            val rbs = r1 - abs(i)
            rSum += r[yi] * rbs; gSum += g[yi] * rbs; bSum += b[yi] * rbs
            if (i > 0) {
                rInSum += sir[0]; gInSum += sir[1]; bInSum += sir[2]
            } else {
                rOutSum += sir[0]; gOutSum += sir[1]; bOutSum += sir[2]
            }
            if (i < hm) yp += w
        }
        yi = x
        var stackPointer = safeRadius
        for (y in 0 until h) {
            pix[yi] = (-0x1000000) or (dv[rSum] shl 16) or (dv[gSum] shl 8) or dv[bSum]
            rSum -= rOutSum; gSum -= gOutSum; bSum -= bOutSum
            val stackStart = stackPointer - safeRadius + div
            val sir = stack[stackStart % div]
            rOutSum -= sir[0]; gOutSum -= sir[1]; bOutSum -= sir[2]
            if (x == 0) vmin[y] = min(y + r1, hm) * w
            val p = x + vmin[y]
            sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
            rInSum += sir[0]; gInSum += sir[1]; bInSum += sir[2]
            rSum += rInSum; gSum += gInSum; bSum += bInSum
            stackPointer = (stackPointer + 1) % div
            val sirNext = stack[stackPointer]
            rOutSum += sirNext[0]; gOutSum += sirNext[1]; bOutSum += sirNext[2]
            rInSum -= sirNext[0]; gInSum -= sirNext[1]; bInSum -= sirNext[2]
            yi += w
        }
    }
    scaled.setPixels(pix, 0, w, 0, 0, w, h)
    return scaled
}
