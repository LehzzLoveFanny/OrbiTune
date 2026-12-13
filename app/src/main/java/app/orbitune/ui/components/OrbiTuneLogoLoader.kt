package app.orbitune.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.SilverBlueGlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated orbital loader mirroring the exact OrbiTune dual-crescent + center-orb icon shape.
 */
@Composable
fun OrbiTuneLogoLoader(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    label: String? = null,
    tint: Color = LocalOrbiTuneColors.current.logoForeground,
) {
    val transition = rememberInfiniteTransition(label = "orbitune_loader")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_rotation",
    )
    val orbPulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )

    Column(
        modifier = modifier.testTag("orbitune_logo_loader"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val s = this.size.minDimension
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            val rOrb = s * 0.145f
            val rInner = s * 0.245f
            val rOuter = s * 0.46f
            val wingBrush = Brush.linearGradient(
                colors = listOf(tint, tint.copy(alpha = 0.86f), SilverBlueGlow.copy(alpha = 0.72f)),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height),
            )

            // Rotating dual-crescent wings matching the OrbiTune icon geometry (background-free)
            rotate(degrees = outerRotation, pivot = Offset(cx, cy)) {
                val topLeftWing = buildCrescentWingPath(cx, cy, rInner, rOuter)
                drawPath(path = topLeftWing, brush = wingBrush)

                // Exact 180-degree opposite crescent wing
                rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                    drawPath(path = topLeftWing, brush = wingBrush)
                }
            }

            // Center pulsing orb
            scale(scale = orbPulse, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tint, tint.copy(alpha = 0.88f)),
                        center = Offset(cx - rOrb * 0.25f, cy - rOrb * 0.25f),
                        radius = rOrb * 1.3f,
                    ),
                    radius = rOrb,
                    center = Offset(cx, cy),
                )
            }
        }

        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalOrbiTuneColors.current.textSecondary,
            )
        }
    }
}

/**
 * Minimal, background-free animated OrbiTune entry loading screen that adapts
 * directly to the user's selected Settings theme background.
 */
@Composable
fun OrbiTuneEntryLoadingScreen(
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val transition = rememberInfiniteTransition(label = "orbitune_entry_loading")

    val orbitPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "entry_orbit_phase",
    )
    val wingRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "entry_wing_rotation",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "entry_breathe",
    )

    val foregroundTint = colors.logoForeground
    val accentTint = colors.accent

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("orbitune_entry_loading_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val driftX = sin(orbitPhase) * 10f
            val driftY = cos(orbitPhase * 2f) * 7f

            Canvas(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer {
                        translationX = driftX
                        translationY = driftY
                        scaleX = breathe
                        scaleY = breathe
                    }
                    .testTag("orbitune_entry_loading_icon"),
            ) {
                val s = size.minDimension
                val cx = size.width / 2f
                val cy = size.height / 2f

                val rOrb = s * 0.14f
                val rInner = s * 0.24f
                val rOuter = s * 0.45f

                val primaryBrush = Brush.linearGradient(
                    colors = listOf(
                        foregroundTint,
                        foregroundTint.copy(alpha = 0.90f),
                        accentTint.copy(alpha = 0.80f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                )

                rotate(degrees = wingRotation, pivot = Offset(cx, cy)) {
                    val leftWing = buildCrescentWingPath(cx, cy, rInner, rOuter)
                    drawPath(path = leftWing, brush = primaryBrush)

                    rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                        drawPath(path = leftWing, brush = primaryBrush)
                    }
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(foregroundTint, accentTint.copy(alpha = 0.85f)),
                        center = Offset(cx - rOrb * 0.2f, cy - rOrb * 0.2f),
                        radius = rOrb * 1.35f,
                    ),
                    radius = rOrb,
                    center = Offset(cx, cy),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "OrbiTune",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.textPrimary,
            )
        }
    }
}

private fun buildCrescentWingPath(
    cx: Float,
    cy: Float,
    rInner: Float,
    rOuter: Float,
): Path = Path().apply {
    moveTo(cx, cy - rOuter)
    arcTo(
        rect = Rect(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter),
        startAngleDegrees = 270f,
        sweepAngleDegrees = -145f,
        forceMoveTo = false,
    )
    lineTo(cx, cy + rInner)
    arcTo(
        rect = Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 180f,
        forceMoveTo = false,
    )
    close()
}

