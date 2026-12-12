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
 * Full-screen in-app entry loading screen featuring a background-free, free-floating animated
 * OrbiTune orbital icon and adapting automatically to the user's selected Settings background theme.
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
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "entry_orbit_phase",
    )
    val wingRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "entry_wing_rotation",
    )
    val wingSpread by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "entry_wing_spread",
    )
    val haloExpand by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "entry_halo_expand",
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
        // Subtle ambient aura tinted cleanly on top of the selected Settings background color
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f + sin(orbitPhase) * size.minDimension * 0.04f
            val centerY = size.height / 2f - 28.dp.toPx() + cos(orbitPhase * 2f) * size.minDimension * 0.03f
            val glowRadius = size.minDimension * (0.34f + wingSpread * 0.06f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentTint.copy(alpha = if (colors.isLight) 0.14f else 0.20f),
                        colors.accentSoft.copy(alpha = if (colors.isLight) 0.06f else 0.09f),
                        Color.Transparent,
                    ),
                    center = Offset(centerX, centerY),
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = Offset(centerX, centerY),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Free-floating, background-free dual-crescent + center-orb OrbiTune icon
            val driftX = sin(orbitPhase) * 18f
            val driftY = cos(orbitPhase * 2f) * 10f
            val tiltZ = sin(orbitPhase) * 7f

            Canvas(
                modifier = Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        translationX = driftX
                        translationY = driftY
                        rotationZ = tiltZ
                    }
                    .testTag("orbitune_entry_loading_icon"),
            ) {
                val s = size.minDimension
                val cx = size.width / 2f
                val cy = size.height / 2f

                // Expanding orbital ripple ring
                val ringRadius = s * (0.34f + haloExpand * 0.24f)
                val ringAlpha = (1f - haloExpand) * (if (colors.isLight) 0.26f else 0.36f)
                drawCircle(
                    color = accentTint.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )

                val rOrb = s * (0.125f + wingSpread * 0.022f)
                val rInner = s * 0.225f
                val rOuter = s * 0.415f
                val wingOffset = s * (0.014f + wingSpread * 0.036f)

                val primaryBrush = Brush.linearGradient(
                    colors = listOf(
                        foregroundTint,
                        foregroundTint.copy(alpha = 0.88f),
                        accentTint.copy(alpha = 0.82f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                )

                // Independent breathing & orbiting crescent wings
                rotate(degrees = wingRotation, pivot = Offset(cx, cy)) {
                    val leftWing = buildCrescentWingPath(cx - wingOffset, cy - wingOffset * 0.35f, rInner, rOuter)
                    drawPath(path = leftWing, brush = primaryBrush)

                    rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                        drawPath(path = leftWing, brush = primaryBrush)
                    }
                }

                // Counter-floating glowing center orb
                val orbCx = cx + cos(orbitPhase * 2f) * s * 0.025f
                val orbCy = cy + sin(orbitPhase * 3f) * s * 0.025f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            foregroundTint,
                            accentTint.copy(alpha = 0.90f),
                        ),
                        center = Offset(orbCx - rOrb * 0.25f, orbCy - rOrb * 0.25f),
                        radius = rOrb * 1.4f,
                    ),
                    radius = rOrb,
                    center = Offset(orbCx, orbCy),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "OrbiTune",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = colors.textPrimary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Subtle wave-bounce loading dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0..2) {
                    val wave = ((sin(orbitPhase * 2f - i * 0.95f) + 1f) * 0.5f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .size((6f + wave * 3f).dp)
                            .graphicsLayer { translationY = -wave * 6f }
                            .clip(CircleShape)
                            .background(accentTint.copy(alpha = 0.38f + wave * 0.62f)),
                    )
                }
            }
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

