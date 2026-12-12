package app.orbitune.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioQuality
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.overlay.IslandConfig
import app.orbitune.overlay.canDrawSystemOverlays
import app.orbitune.ui.theme.LocalOrbiTuneColors

@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    appIconVariant: AppIconVariant,
    audioQuality: AudioQuality,
    dynamicIslandConfig: IslandConfig,
    appLanguage: AppLanguage,
    favoritesCount: Int,
    historyCount: Int,
    playlistsCount: Int,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenView: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenDynamicIsland: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val hasOverlayPerm = canDrawSystemOverlays(context)

    val diStatus = when {
        !dynamicIslandConfig.enabled -> s.diStatusOff
        !hasOverlayPerm -> s.diStatusNeedsPermission
        else -> s.diStatusOutsideActive
    }

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = s.back,
                        tint = colors.textPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.settingsHubSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Appearance, Lyrics & Dynamic Island Group
        item {
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.Palette,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.settingsCategoryView,
                    subtitle = "${s.themeLabel(themeMode)} • ${s.appIconLabel(appIconVariant)}",
                    testTag = "settings_category_view",
                    onClick = onOpenView,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Lyrics,
                    iconTint = Color(0xFFFF375F),
                    title = s.settingsCategoryLyrics,
                    subtitle = s.lyricsSettingsDesc,
                    testTag = "settings_category_lyrics",
                    onClick = onOpenLyrics,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.GraphicEq,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.settingsCategoryDynamicIsland,
                    subtitle = diStatus,
                    testTag = "settings_category_dynamic_island",
                    onClick = onOpenDynamicIsland,
                )
            }
        }

        // Audio & Language Group
        item {
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.HighQuality,
                    iconTint = Color(0xFF34C759),
                    title = s.settingsCategoryQuality,
                    subtitle = s.qualityLabel(audioQuality),
                    testTag = "settings_category_quality",
                    onClick = onOpenQuality,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Language,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.settingsCategoryLanguage,
                    subtitle = appLanguage.nativeName,
                    testTag = "settings_category_language",
                    onClick = onOpenLanguage,
                )
            }
        }

        // Data Group
        item {
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.Backup,
                    iconTint = Color(0xFF64D2FF),
                    title = s.settingsCategoryBackup,
                    subtitle = formatLocalized(s.backupSummaryFmt, favoritesCount, playlistsCount, historyCount),
                    testTag = "settings_category_backup",
                    onClick = onOpenBackup,
                )
            }
        }
    }
}

@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun SettingsCategoryRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
        )
    }
}
