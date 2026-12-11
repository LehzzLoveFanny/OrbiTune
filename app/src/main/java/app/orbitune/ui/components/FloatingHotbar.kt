package app.orbitune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.theme.LocalOrbiTuneColors

enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SEARCH(Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    LIBRARY(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
    ACCOUNT(Icons.Filled.Person, Icons.Outlined.Person, "nav_account");

    fun label(s: AppStrings): String = when (this) {
        HOME -> s.navHome
        SEARCH -> s.navSearch
        LIBRARY -> s.navLibrary
        ACCOUNT -> s.navAccount
    }
}

/**
 * Liquid Glass Floating Hotbar with a metallic silver-glass pill indicator that smoothly
 * slides between active tabs on tap or horizontal drag.
 */
@Composable
fun FloatingHotbar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val tabs = MainTab.entries
    val selectedIndex = selectedTab.ordinal.coerceIn(0, tabs.lastIndex)

    val outerGlassGradient = if (colors.isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xF5FFFFFF),
                Color(0xECF0F4FA),
                Color(0xE2E2E9F4),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xEB1B212E),
                Color(0xE00F131C),
                Color(0xEB090C12),
            ),
        )
    }

    val outerRimBrush = Brush.linearGradient(
        colors = if (colors.isLight) {
            listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFCCD7E8).copy(alpha = 0.78f),
                Color(0xFFAEC0D8).copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.88f),
            )
        } else {
            listOf(
                Color(0xFFDCEBFF).copy(alpha = 0.48f),
                Color(0xFF9EB4D2).copy(alpha = 0.22f),
                Color(0xFF6B7B94).copy(alpha = 0.14f),
                Color(0xFFDCEBFF).copy(alpha = 0.34f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(700f, 220f),
    )

    val silverPillGradient = if (colors.isLight) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFE6EDF7),
                Color(0xFFC9D5E6),
                Color(0xFFF4F7FC),
            ),
            start = Offset(0f, 0f),
            end = Offset(240f, 180f),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0x88EDF4FF),
                Color(0x5CDCEBFF),
                Color(0x3D9FB4D2),
                Color(0x6BE4EEFC),
            ),
            start = Offset(0f, 0f),
            end = Offset(240f, 180f),
        )
    }

    val silverPillBorder = Brush.linearGradient(
        colors = if (colors.isLight) {
            listOf(
                Color.White,
                Color(0xFFB4C3D8),
                Color(0xFFF6F9FD),
            )
        } else {
            listOf(
                Color(0xFFF2F7FF).copy(alpha = 0.88f),
                Color(0xFFB6D2FF).copy(alpha = 0.42f),
                Color(0xFFDCEBFF).copy(alpha = 0.68f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(180f, 140f),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = if (colors.isLight) 18.dp else 14.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = Color(0x448CA0B8),
                    spotColor = Color(0x448CA0B8),
                )
                .clip(RoundedCornerShape(32.dp))
                .background(outerGlassGradient)
                .border(
                    width = 1.1.dp,
                    brush = outerRimBrush,
                    shape = RoundedCornerShape(32.dp),
                )
                .drawBehind {
                    // Subtle refractive specular streak across the top glass edge
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (colors.isLight) 0.72f else 0.28f),
                                Color.Transparent,
                            ),
                        ),
                        topLeft = Offset(size.width * 0.12f, 1.5.dp.toPx()),
                        size = Size(size.width * 0.76f, 1.4.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                },
            shape = RoundedCornerShape(32.dp),
            color = Color.Transparent,
            shadowElevation = 0.dp,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val totalWidthDp = maxWidth
                val tabWidthDp = totalWidthDp / tabs.size
                val indicatorOffsetDp by animateDpAsState(
                    targetValue = tabWidthDp * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.76f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "silver_glass_slide",
                )

                var dragX by remember { mutableFloatStateOf(0f) }

                // Sliding Metallic Silver Liquid Glass Active Indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffsetDp)
                        .width(tabWidthDp)
                        .height(54.dp)
                        .padding(horizontal = 1.dp)
                        .shadow(
                            elevation = if (colors.isLight) 6.dp else 4.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = Color(0x55A4B2C4),
                            spotColor = Color(0x55A4B2C4),
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .background(silverPillGradient)
                        .border(
                            width = 1.dp,
                            brush = silverPillBorder,
                            shape = RoundedCornerShape(26.dp),
                        )
                        .drawBehind {
                            // Top inner silver-white glass gleam
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = if (colors.isLight) 0.90f else 0.55f),
                                        Color.Transparent,
                                    ),
                                ),
                                topLeft = Offset(size.width * 0.16f, 2.dp.toPx()),
                                size = Size(size.width * 0.68f, 1.5.dp.toPx()),
                                cornerRadius = CornerRadius(2f, 2f),
                            )
                        }
                        .testTag("hotbar_silver_glass_indicator"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(tabs.size) {
                            detectHorizontalDragGestures(
                                onDragStart = { start -> dragX = start.x },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragX = change.position.x.coerceIn(0f, size.width.toFloat())
                                    val targetIdx = ((dragX / size.width.toFloat()) * tabs.size)
                                        .toInt()
                                        .coerceIn(0, tabs.lastIndex)
                                    if (tabs[targetIdx] != selectedTab) {
                                        onSelectTab(tabs[targetIdx])
                                    }
                                },
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (colors.isLight) Color(0xFF1A2434) else Color.White
                            } else {
                                if (colors.isLight) Color(0xFF566274) else Color(0xFFB3BCCB)
                            },
                            animationSpec = tween(200),
                            label = "tab_color",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "tab_scale",
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelectTab(tab) },
                                )
                                .testTag(tab.testTag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            ) {
                                val tabLabel = tab.label(s)
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tabLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
