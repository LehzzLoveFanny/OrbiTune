package app.orbitune.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.SilverBlueGlow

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

            // Rotating dual-crescent wings matching the uploaded OrbiTune icon geometry
            rotate(degrees = outerRotation, pivot = Offset(cx, cy)) {
                val topLeftWing = Path().apply {
                    // Start on top vertical axis at outer radius
                    moveTo(cx, cy - rOuter)
                    // Sweep counter-clockwise around the left side down to the horizontal inner seam
                    arcTo(
                        rect = Rect(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = -145f,
                        forceMoveTo = false,
                    )
                    // Flat step inward toward the lower-center vertical axis
                    lineTo(cx, cy + rInner)
                    // Inner crescent arc around the orb back up to top vertical cut
                    arcTo(
                        rect = Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner),
                        startAngleDegrees = 90f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false,
                    )
                    close()
                }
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
