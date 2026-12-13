package app.orbitune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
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
 * iOS 26-inspired Liquid Glass Floating Hotbar with an elastic droplet pill
 * that smoothly morphs & slides across tabs on tap or horizontal drag.
 */
@Composable
fun FloatingHotbar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current
    val tabs = MainTab.entries
    val selectedIndex = selectedTab.ordinal.coerceIn(0, tabs.lastIndex)

    val dropletStretch = remember { Animatable(1f) }
    LaunchedEffect(selectedTab) {
        dropletStretch.snapTo(1.14f)
        dropletStretch.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.56f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val outerGlassGradient = if (colors.isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xE8FFFFFF),
                Color(0xD8F2F6FC),
                Color(0xDEE6EEF9),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xD81D2433),
                Color(0xCC111621),
                Color(0xDA0B0E16),
            ),
        )
    }

    val outerRimBrush = Brush.linearGradient(
        colors = if (colors.isLight) {
            listOf(
                Color.White,
                colors.accent.copy(alpha = 0.30f),
                Color(0xFFB6C7E0).copy(alpha = 0.68f),
                Color.White.copy(alpha = 0.94f),
            )
        } else {
            listOf(
                Color(0xFFF0F6FF).copy(alpha = 0.56f),
                colors.accent.copy(alpha = 0.36f),
                Color(0xFF7286A8).copy(alpha = 0.22f),
                Color(0xFFDCEBFF).copy(alpha = 0.42f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(720f, 220f),
    )

    val dropletGradient = if (colors.isLight) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFEBF2FC),
                colors.accentSoft.copy(alpha = 0.85f),
                Color(0xFFF6FAFF),
            ),
            start = Offset(0f, 0f),
            end = Offset(240f, 180f),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0x7CF4F8FF),
                colors.accent.copy(alpha = 0.34f),
                Color(0x3D9CB4D8),
                Color(0x64E4EEFC),
            ),
            start = Offset(0f, 0f),
            end = Offset(240f, 180f),
        )
    }

    val dropletBorder = Brush.linearGradient(
        colors = if (colors.isLight) {
            listOf(
                Color.White,
                colors.accent.copy(alpha = 0.42f),
                Color(0xFFF8FBFF),
            )
        } else {
            listOf(
                Color(0xFFF6FAFF).copy(alpha = 0.92f),
                colors.accent.copy(alpha = 0.52f),
                Color(0xFFDCEBFF).copy(alpha = 0.72f),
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
                    elevation = if (colors.isLight) 20.dp else 14.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = if (colors.isLight) Color(0x467E96B8) else Color(0x55000000),
                    spotColor = if (colors.isLight) Color(0x467E96B8) else Color(0x55000000),
                )
                .clip(RoundedCornerShape(34.dp))
                .background(outerGlassGradient)
                .border(
                    width = 1.15.dp,
                    brush = outerRimBrush,
                    shape = RoundedCornerShape(34.dp),
                )
                .drawBehind {
                    // iOS 26 specular top edge shimmer
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (colors.isLight) 0.85f else 0.36f),
                                Color.Transparent,
                            ),
                        ),
                        topLeft = Offset(size.width * 0.10f, 1.5.dp.toPx()),
                        size = Size(size.width * 0.80f, 1.4.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                },
            shape = RoundedCornerShape(34.dp),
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
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "liquid_droplet_slide",
                )

                var dragX by remember { mutableFloatStateOf(0f) }

                // Elastic Liquid Glass Droplet Indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffsetDp)
                        .width(tabWidthDp)
                        .height(54.dp)
                        .padding(horizontal = 1.dp)
                        .graphicsLayer {
                            val sx = dropletStretch.value
                            val sy = 1f - ((sx - 1f) * 0.45f)
                            scaleX = sx
                            scaleY = sy
                        }
                        .shadow(
                            elevation = if (colors.isLight) 8.dp else 6.dp,
                            shape = RoundedCornerShape(27.dp),
                            ambientColor = colors.accent.copy(alpha = 0.28f),
                            spotColor = colors.accent.copy(alpha = 0.28f),
                        )
                        .clip(RoundedCornerShape(27.dp))
                        .background(dropletGradient)
                        .border(
                            width = 1.1.dp,
                            brush = dropletBorder,
                            shape = RoundedCornerShape(27.dp),
                        )
                        .drawBehind {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = if (colors.isLight) 0.94f else 0.60f),
                                        Color.Transparent,
                                    ),
                                ),
                                topLeft = Offset(size.width * 0.14f, 2.dp.toPx()),
                                size = Size(size.width * 0.72f, 1.6.dp.toPx()),
                                cornerRadius = CornerRadius(2f, 2f),
                            )
                        }
                        .testTag("hotbar_silver_glass_indicator"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(tabs.size, selectedTab) {
                            detectHorizontalDragGestures(
                                onDragStart = { start -> dragX = start.x },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragX = change.position.x.coerceIn(0f, size.width.toFloat())
                                    val targetIdx = ((dragX / size.width.toFloat()) * tabs.size)
                                        .toInt()
                                        .coerceIn(0, tabs.lastIndex)
                                    if (tabs[targetIdx] != selectedTab) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                if (colors.isLight) Color(0xFF0E1B30) else Color.White
                            } else {
                                if (colors.isLight) Color(0xFF536075) else Color(0xFFB4BED0)
                            },
                            animationSpec = tween(200),
                            label = "tab_color",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.09f else 0.96f,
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
