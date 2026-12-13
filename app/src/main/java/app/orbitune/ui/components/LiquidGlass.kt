package app.orbitune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.ui.theme.LocalOrbiTuneColors

@Composable
fun liquidGlassFillBrush(
    emphasized: Boolean = false,
): Brush {
    val colors = LocalOrbiTuneColors.current
    return if (colors.isLight) {
        if (emphasized) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFAFFFFFF),
                    Color(0xECF3F7FD),
                    Color(0xE0E5EEF9),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xF0FFFFFF),
                    Color(0xDCF6F9FE),
                ),
            )
        }
    } else {
        if (emphasized) {
            Brush.verticalGradient(
                listOf(
                    Color(0xE6202737),
                    Color(0xDA141925),
                    Color(0xE40D111A),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xCC1B2230),
                    Color(0xBF111622),
                ),
            )
        }
    }
}

@Composable
fun liquidGlassRimBrush(
    highlighted: Boolean = false,
): Brush {
    val colors = LocalOrbiTuneColors.current
    return Brush.linearGradient(
        colors = if (colors.isLight) {
            if (highlighted) {
                listOf(
                    Color.White,
                    colors.accent.copy(alpha = 0.42f),
                    Color(0xFFC2D2E8).copy(alpha = 0.72f),
                    Color.White.copy(alpha = 0.92f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xFFC8D6EA).copy(alpha = 0.65f),
                    Color(0xFFADC0DA).copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.85f),
                )
            }
        } else {
            if (highlighted) {
                listOf(
                    Color(0xFFF0F6FF).copy(alpha = 0.62f),
                    colors.accent.copy(alpha = 0.44f),
                    Color(0xFF7D93B3).copy(alpha = 0.24f),
                    Color(0xFFDCEBFF).copy(alpha = 0.48f),
                )
            } else {
                listOf(
                    Color(0xFFDCEBFF).copy(alpha = 0.36f),
                    Color(0xFF8AA2C4).copy(alpha = 0.16f),
                    Color(0xFF5D708E).copy(alpha = 0.12f),
                    Color(0xFFDCEBFF).copy(alpha = 0.28f),
                )
            }
        },
        start = Offset(0f, 0f),
        end = Offset(640f, 240f),
    )
}

@Composable
fun Modifier.liquidGlassCard(
    cornerRadius: Dp = 22.dp,
    emphasized: Boolean = false,
    highlighted: Boolean = false,
    elevation: Dp = if (LocalOrbiTuneColors.current.isLight) 10.dp else 6.dp,
): Modifier {
    val colors = LocalOrbiTuneColors.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fillBrush = liquidGlassFillBrush(emphasized = emphasized)
    val rimBrush = liquidGlassRimBrush(highlighted = highlighted)
    val sheenAlpha = if (colors.isLight) 0.72f else 0.26f

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (colors.isLight) Color(0x366D85A8) else Color(0x44000000),
            spotColor = if (colors.isLight) Color(0x366D85A8) else Color(0x44000000),
        )
        .clip(shape)
        .background(fillBrush)
        .border(width = 1.dp, brush = rimBrush, shape = shape)
        .drawBehind {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = sheenAlpha),
                        Color.Transparent,
                    ),
                ),
                topLeft = Offset(size.width * 0.10f, 1.5.dp.toPx()),
                size = Size(size.width * 0.80f, 1.2.dp.toPx()),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
}
