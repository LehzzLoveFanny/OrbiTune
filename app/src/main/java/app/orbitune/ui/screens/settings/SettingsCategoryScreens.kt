package app.orbitune.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.core.AppIconManager
import app.orbitune.core.LyricsTranslator
import app.orbitune.data.backup.BackupManager
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.model.LyricsRenderEngine
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.ThemeAccentMode
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.CustomizerSelectionDialog
import app.orbitune.ui.components.CustomizerTriggerRow
import app.orbitune.ui.components.DialogChoiceCard
import app.orbitune.ui.components.NowPlayingCustomizerSections
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.PlayerFontManager
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
internal fun SettingsSubpageHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_subpage_back"),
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
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
fun ViewSettingsScreen(
    prefs: OrbiTunePreferences,
    themeMode: AppThemeMode,
    appIconVariant: AppIconVariant,
    nowPlayingConfig: NowPlayingConfig,
    bottomContentPadding: Dp,
    onOpenLyricsSettings: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showThemePopup by remember { mutableStateOf(false) }
    var showAccentPopup by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_view_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryView,
                subtitle = s.viewSettingsDesc,
                onBack = onBack,
            )
        }

        // Theme Mode & OrbiTune Accent Lock + Ambient Visualizer Backdrop
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CustomizerTriggerRow(
                        icon = Icons.Filled.Palette,
                        iconTint = colors.accent,
                        title = s.themeLabel(themeMode),
                        currentValue = s.themeSubtitle(themeMode),
                        testTag = "view_open_theme_popup",
                        onClick = { showThemePopup = true },
                    )
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                    CustomizerTriggerRow(
                        icon = Icons.Filled.ColorLens,
                        iconTint = Color(0xFF5A9DF8),
                        title = s.themeAccentLockTitle,
                        currentValue = s.themeAccentLabel(nowPlayingConfig.themeAccentMode),
                        testTag = "view_open_accent_lock_popup",
                        onClick = { showAccentPopup = true },
                    )
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                    LyricsSwitchRow(
                        icon = Icons.Filled.AutoAwesome,
                        iconTint = Color(0xFFBF5AF2),
                        title = s.ambientMotionTitle,
                        subtitle = s.ambientMotionDesc,
                        checked = nowPlayingConfig.ambientMotionEnabled,
                        testTag = "view_ambient_motion_switch",
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(ambientMotionEnabled = enabled))
                            }
                        },
                    )
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                    LyricsSwitchRow(
                        icon = Icons.Filled.GraphicEq,
                        iconTint = Color(0xFF34C759),
                        title = s.visualizerBackdropTitle,
                        subtitle = s.visualizerBackdropDesc,
                        checked = nowPlayingConfig.visualizerBackdropEnabled,
                        testTag = "view_visualizer_backdrop_switch",
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(visualizerBackdropEnabled = enabled))
                            }
                        },
                    )
                }
            }
        }

        item {
            AppIconSelectorCard(
                selectedVariant = appIconVariant,
                onSelectVariant = { variant ->
                    scope.launch {
                        prefs.setAppIconVariant(variant)
                        AppIconManager.applyIcon(context, variant)
                        Toast.makeText(
                            context,
                            formatLocalized(s.appIconUpdatedToastFmt, s.appIconLabel(variant)),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }

        item {
            Text(
                text = s.customizePlayerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                NowPlayingCustomizerSections(
                    prefs = prefs,
                    config = nowPlayingConfig,
                    onOpenLyricsSettings = onOpenLyricsSettings,
                )
            }
        }
    }

    if (showThemePopup) {
        CustomizerSelectionDialog(
            title = s.settingsCategoryView,
            onDismiss = { showThemePopup = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    val swatchPrimary = when (mode) {
                        AppThemeMode.WHITE -> Color(0xFFFFFFFF)
                        AppThemeMode.CHARCOAL -> Color(0xFF252830)
                        AppThemeMode.DARK_ORIGINAL -> Color(0xFF101216)
                        AppThemeMode.AMOLED -> Color(0xFF000000)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colors.accent else colors.divider,
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                scope.launch { prefs.setThemeMode(mode) }
                                showThemePopup = false
                            }
                            .testTag("theme_option_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) colors.accentSoft else colors.surfaceElevated,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchPrimary)
                                    .border(1.5.dp, colors.divider, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.themeLabel(mode),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = s.themeSubtitle(mode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccentPopup) {
        CustomizerSelectionDialog(
            title = s.themeAccentLockTitle,
            onDismiss = { showAccentPopup = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeAccentMode.entries.forEach { accent ->
                    DialogChoiceCard(
                        title = s.themeAccentLabel(accent),
                        subtitle = accent.name.replace("_", " "),
                        selected = accent == nowPlayingConfig.themeAccentMode,
                        testTag = "accent_lock_option_${accent.name.lowercase()}",
                        onClick = {
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(themeAccentMode = accent))
                            }
                            showAccentPopup = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconSelectorCard(
    selectedVariant: AppIconVariant,
    onSelectVariant: (AppIconVariant) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val rows = remember { AppIconVariant.entries.chunked(3) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(22.dp))
            .testTag("view_app_icon_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(selectedVariant.backgroundColorArgb))
                        .border(1.dp, colors.divider, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = AppIconManager.drawableRes(selectedVariant)),
                        contentDescription = s.appIconLabel(selectedVariant),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.appIconSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${s.appIconLabel(selectedVariant)} • ${s.appIconDescription(selectedVariant)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = s.appIconSectionSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowVariants ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowVariants.forEach { variant ->
                            val isSelected = variant == selectedVariant
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onSelectVariant(variant) }
                                    .testTag("app_icon_option_${variant.id}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) colors.accentSoft else colors.surfaceElevated,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(modifier = Modifier.size(58.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color(variant.backgroundColorArgb))
                                                .border(
                                                    width = 1.dp,
                                                    color = if (variant.isLightBackground) {
                                                        Color.Black.copy(alpha = 0.12f)
                                                    } else {
                                                        Color.White.copy(alpha = 0.14f)
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Image(
                                                painter = painterResource(id = AppIconManager.drawableRes(variant)),
                                                contentDescription = s.appIconLabel(variant),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accent),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = s.appIconLabel(variant),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) colors.accent else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class LyricsPopupKind {
    RENDER_ENGINE,
    TEXT_SIZE,
    TARGET_LANG,
    SYNC_OFFSET,
}

@Composable
fun LyricsSettingsScreen(
    prefs: OrbiTunePreferences,
    nowPlayingConfig: NowPlayingConfig,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenLockScreenMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activePopup by remember { mutableStateOf<LyricsPopupKind?>(null) }

    BackHandler(onBack = onBack)

    val offsetSec = nowPlayingConfig.lyricsSyncOffsetMs / 1000f

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_lyrics_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryLyrics,
                subtitle = s.lyricsSettingsDesc,
                onBack = onBack,
            )
        }

        // Lyric Engine, Text Size & Sync Pop-Up Triggers
        item {
            SettingsGroupCard {
                CustomizerTriggerRow(
                    icon = Icons.Filled.AutoAwesome,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.lyricsEngineTitle,
                    currentValue = s.lyricsRenderEngineLabel(nowPlayingConfig.lyricsRenderEngine),
                    testTag = "lyrics_open_engine_popup",
                    onClick = { activePopup = LyricsPopupKind.RENDER_ENGINE },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.FormatSize,
                    iconTint = Color(0xFFFF375F),
                    title = s.lyricTextSizeTitle,
                    currentValue = formatLocalized(s.textSizeFmt, (nowPlayingConfig.lyricTextScale * 100f).roundToInt()),
                    testTag = "lyrics_open_size_popup",
                    onClick = { activePopup = LyricsPopupKind.TEXT_SIZE },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.Timer,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.syncOffsetTitle,
                    currentValue = formatLocalized(s.syncOffsetFmt, offsetSec),
                    testTag = "lyrics_open_sync_popup",
                    onClick = { activePopup = LyricsPopupKind.SYNC_OFFSET },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.Language,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.translationTargetLangTitle,
                    currentValue = LyricsTranslator.languageLabel(nowPlayingConfig.lyricsTranslationLang),
                    testTag = "lyrics_open_lang_popup",
                    onClick = { activePopup = LyricsPopupKind.TARGET_LANG },
                )
            }
        }

        // Switches: Translate Lyrics, Auto Romanization, Lock Screen Lyrics, Bottom Blur
        item {
            SettingsGroupCard {
                LyricsSwitchRow(
                    icon = Icons.Filled.Translate,
                    iconTint = Color(0xFF34C759),
                    title = s.translateLyricsTitle,
                    subtitle = s.translateLyricsDesc,
                    checked = nowPlayingConfig.lyricsTranslationEnabled,
                    testTag = "lyrics_translate_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsTranslationEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.Tune,
                    iconTint = Color(0xFF64D2FF),
                    title = s.romanizationTitle,
                    subtitle = s.romanizationDesc,
                    checked = nowPlayingConfig.lyricsRomanizationEnabled,
                    testTag = "lyrics_romanize_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsRomanizationEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.LockOpen,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.lockScreenLyricsTitle,
                    subtitle = s.lockScreenLyricsDesc,
                    checked = nowPlayingConfig.lockScreenLyricsEnabled,
                    testTag = "lyrics_lockscreen_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lockScreenLyricsEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.LockOpen,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.lockScreenFullModeTitle,
                    subtitle = s.lockScreenFullModeDesc,
                    checked = nowPlayingConfig.lockScreenFullModeEnabled,
                    testTag = "lyrics_lockscreen_full_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lockScreenFullModeEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.LockOpen,
                    iconTint = Color(0xFF34C759),
                    title = s.openLockScreenModeAction,
                    currentValue = s.open,
                    testTag = "lyrics_open_lockscreen_preview",
                    onClick = onOpenLockScreenMode,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.BlurOn,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.bottomBlurTitle,
                    subtitle = s.bottomBlurDesc,
                    checked = nowPlayingConfig.bottomBlurEnabled,
                    testTag = "lyrics_blur_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(bottomBlurEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.VisibilityOff,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.lyricsZenAutoHideTitle,
                    subtitle = s.lyricsZenAutoHideDesc,
                    checked = nowPlayingConfig.lyricsZenAutoHide,
                    testTag = "lyrics_zen_autohide_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsZenAutoHide = enabled))
                        }
                    },
                )
            }
        }
    }

    when (activePopup) {
        LyricsPopupKind.RENDER_ENGINE -> {
            CustomizerSelectionDialog(
                title = s.lyricsEngineTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.lyricsEngineDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    LyricsRenderEngine.entries.forEach { engine ->
                        DialogChoiceCard(
                            title = s.lyricsRenderEngineLabel(engine),
                            subtitle = engine.name,
                            selected = nowPlayingConfig.lyricsRenderEngine == engine,
                            testTag = "lyrics_engine_option_${engine.name.lowercase()}",
                            onClick = {
                                scope.launch {
                                    prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsRenderEngine = engine))
                                }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }
        LyricsPopupKind.TEXT_SIZE -> {
            CustomizerSelectionDialog(
                title = s.lyricTextSizeTitle,
                onDismiss = { activePopup = null },
            ) {
                val resolved = PlayerFontManager.resolveFont(context, nowPlayingConfig)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = formatLocalized(s.textSizeFmt, (nowPlayingConfig.lyricTextScale * 100f).roundToInt()),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                    Slider(
                        value = nowPlayingConfig.lyricTextScale.coerceIn(0.80f, 1.40f),
                        onValueChange = { scale ->
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricTextScale = scale))
                            }
                        },
                        valueRange = 0.80f..1.40f,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.background)
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = s.diSampleLyricLine,
                                fontFamily = resolved.fontFamily,
                                fontWeight = resolved.fontWeight,
                                fontSize = (20f * nowPlayingConfig.lyricTextScale).sp,
                                lineHeight = (24f * nowPlayingConfig.lyricTextScale).sp,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = s.fontPreviewSample,
                                fontFamily = resolved.fontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = (16f * nowPlayingConfig.lyricTextScale).sp,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        LyricsPopupKind.SYNC_OFFSET -> {
            CustomizerSelectionDialog(
                title = s.syncOffsetTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = formatLocalized(s.syncOffsetFmt, offsetSec),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                    Slider(
                        value = offsetSec.coerceIn(-2.0f, 2.0f),
                        onValueChange = { value ->
                            val snapped = (value * 10f).roundToLong() * 100L
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsSyncOffsetMs = snapped))
                            }
                        },
                        valueRange = -2.0f..2.0f,
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsSyncOffsetMs = 0L))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(s.resetOffset)
                    }
                }
            }
        }

        LyricsPopupKind.TARGET_LANG -> {
            CustomizerSelectionDialog(
                title = s.translationTargetLangTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LyricsTranslator.supportedLanguages.forEach { (code, label) ->
                        DialogChoiceCard(
                            title = label,
                            subtitle = code.uppercase(),
                            selected = nowPlayingConfig.lyricsTranslationLang == code,
                            testTag = "lyrics_target_lang_$code",
                            onClick = {
                                scope.launch {
                                    prefs.updateNowPlayingConfig(nowPlayingConfig.copy(lyricsTranslationLang = code))
                                }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }

        null -> Unit
    }
}

@Composable
private fun LyricsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

private enum class QualityPopupKind {
    WIFI_QUALITY,
    CELLULAR_QUALITY,
    CROSSFADE,
}

@Composable
fun QualitySettingsScreen(
    prefs: OrbiTunePreferences,
    audioPlaybackConfig: AudioPlaybackConfig,
    eqState: EqualizerState,
    sleepTimerState: SleepTimerState,
    bottomContentPadding: Dp,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onBack: () -> Unit,
    onOpenAudioEffects: () -> Unit = {},
    onOpenBpmMetronome: () -> Unit = {},
    onOpenWakeAlarm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var activePopup by remember { mutableStateOf<QualityPopupKind?>(null) }

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_quality_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryQuality,
                subtitle = s.qualitySettingsDesc,
                onBack = onBack,
            )
        }

        // Network-Specific Audio Quality & Playback Enhancements (Pop-ups)
        item {
            SettingsGroupCard {
                CustomizerTriggerRow(
                    icon = Icons.Filled.Wifi,
                    iconTint = Color(0xFF34C759),
                    title = s.wifiQualityTitle,
                    currentValue = s.qualityLabel(audioPlaybackConfig.wifiQuality),
                    testTag = "quality_open_wifi_popup",
                    onClick = { activePopup = QualityPopupKind.WIFI_QUALITY },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.CellTower,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.cellularQualityTitle,
                    currentValue = s.qualityLabel(audioPlaybackConfig.cellularQuality),
                    testTag = "quality_open_cellular_popup",
                    onClick = { activePopup = QualityPopupKind.CELLULAR_QUALITY },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.GraphicEq,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.crossfadeTitle,
                    currentValue = if (audioPlaybackConfig.crossfadeSec == 0) {
                        s.crossfadeOff
                    } else {
                        formatLocalized(s.crossfadeSecFmt, audioPlaybackConfig.crossfadeSec)
                    },
                    testTag = "quality_open_crossfade_popup",
                    onClick = { activePopup = QualityPopupKind.CROSSFADE },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.VolumeUp,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.normalizationTitle,
                    subtitle = s.normalizationDesc,
                    checked = audioPlaybackConfig.volumeNormalization,
                    testTag = "quality_normalization_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(volumeNormalization = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.Radio,
                    iconTint = Color(0xFF34C759),
                    title = s.smartAutoplayTitle,
                    subtitle = s.smartAutoplayDesc,
                    checked = audioPlaybackConfig.smartAutoplayEnabled,
                    testTag = "quality_smart_autoplay_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(smartAutoplayEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.Vibration,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.shakeToSkipTitle,
                    subtitle = s.shakeToSkipDesc,
                    checked = audioPlaybackConfig.shakeToSkipEnabled,
                    testTag = "quality_shake_skip_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(shakeToSkipEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.VolumeUp,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.volumeKeySkipTitle,
                    subtitle = s.volumeKeySkipDesc,
                    checked = audioPlaybackConfig.volumeKeySkipEnabled,
                    testTag = "quality_volume_skip_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(volumeKeySkipEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.Equalizer,
                    iconTint = Color(0xFF34C759),
                    title = s.autoEqProfileTitle,
                    subtitle = s.autoEqProfileDesc,
                    checked = audioPlaybackConfig.autoEqProfileEnabled,
                    testTag = "quality_auto_eq_profile_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(autoEqProfileEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.Timer,
                    iconTint = Color(0xFF0A84FF),
                    title = s.skipSilenceTitle,
                    subtitle = s.skipSilenceDesc,
                    checked = audioPlaybackConfig.skipSilenceEnabled,
                    testTag = "quality_skip_silence_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(skipSilenceEnabled = enabled))
                        }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                LyricsSwitchRow(
                    icon = Icons.Filled.VolumeUp,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.loudnessLimiterTitle,
                    subtitle = s.loudnessLimiterDesc,
                    checked = audioPlaybackConfig.loudnessLimiterEnabled,
                    testTag = "quality_loudness_limiter_switch",
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(loudnessLimiterEnabled = enabled))
                        }
                    },
                )
            }
        }

        item {
            Text(
                text = s.audioToolsSection,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.Speed,
                    iconTint = Color(0xFF34C759),
                    title = s.audioEffectsTitle,
                    subtitle = "${s.effectPresetLabel(audioPlaybackConfig.effectPreset)} • ${audioPlaybackConfig.playbackSpeed}x",
                    testTag = "settings_audio_effects_button",
                    onClick = onOpenAudioEffects,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Equalizer,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.equalizerTitle,
                    subtitle = if (eqState.enabled) s.eqStatusEnabled else s.eqStatusOff,
                    testTag = "settings_equalizer_button",
                    onClick = onOpenEqualizer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Bedtime,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.sleepTimerTitle,
                    subtitle = if (sleepTimerState.isActive) s.timerActiveShort else null,
                    testTag = "settings_sleep_timer_button",
                    onClick = onOpenSleepTimer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.GraphicEq,
                    iconTint = Color(0xFF64D2FF),
                    title = s.bpmMetronomeTitle,
                    subtitle = s.bpmMetronomeDesc,
                    testTag = "settings_bpm_metronome_button",
                    onClick = onOpenBpmMetronome,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Timer,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.wakeAlarmTitle,
                    subtitle = s.wakeAlarmDesc,
                    testTag = "settings_wake_alarm_button",
                    onClick = onOpenWakeAlarm,
                )
            }
        }
    }

    when (activePopup) {
        QualityPopupKind.WIFI_QUALITY -> {
            CustomizerSelectionDialog(
                title = s.wifiQualityTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioQuality.entries.forEach { quality ->
                        DialogChoiceCard(
                            title = s.qualityLabel(quality),
                            subtitle = s.qualityDescription(quality),
                            selected = quality == audioPlaybackConfig.wifiQuality,
                            testTag = "wifi_quality_${quality.name.lowercase()}",
                            onClick = {
                                scope.launch {
                                    prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(wifiQuality = quality))
                                }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }

        QualityPopupKind.CELLULAR_QUALITY -> {
            CustomizerSelectionDialog(
                title = s.cellularQualityTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioQuality.entries.forEach { quality ->
                        DialogChoiceCard(
                            title = s.qualityLabel(quality),
                            subtitle = s.qualityDescription(quality),
                            selected = quality == audioPlaybackConfig.cellularQuality,
                            testTag = "cellular_quality_${quality.name.lowercase()}",
                            onClick = {
                                scope.launch {
                                    prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(cellularQuality = quality))
                                }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }

        QualityPopupKind.CROSSFADE -> {
            CustomizerSelectionDialog(
                title = s.crossfadeTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (audioPlaybackConfig.crossfadeSec == 0) {
                            s.crossfadeOff
                        } else {
                            formatLocalized(s.crossfadeSecFmt, audioPlaybackConfig.crossfadeSec)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                    Text(
                        text = s.crossfadeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Slider(
                        value = audioPlaybackConfig.crossfadeSec.toFloat(),
                        onValueChange = { v ->
                            scope.launch {
                                prefs.updateAudioPlaybackConfig(
                                    audioPlaybackConfig.copy(crossfadeSec = v.roundToInt().coerceIn(0, 8)),
                                )
                            }
                        },
                        valueRange = 0f..8f,
                        steps = 7,
                    )
                }
            }
        }

        null -> Unit
    }
}

@Composable
fun LanguageSettingsScreen(
    prefs: OrbiTunePreferences,
    currentLanguage: AppLanguage,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    val filteredLanguages = remember(filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            AppLanguage.entries
        } else {
            AppLanguage.entries.filter { lang ->
                lang.nativeName.lowercase().contains(q) ||
                    lang.englishName.lowercase().contains(q) ||
                    lang.code.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_language_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryLanguage,
                subtitle = s.languageSettingsDesc,
                onBack = onBack,
            )
        }

        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text(s.languageFilterPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = s.clear)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.divider,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_search_input"),
            )
        }

        if (filteredLanguages.isEmpty()) {
            item {
                Text(
                    text = s.languageNoMatch,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            items(filteredLanguages, key = { it.code }) { lang ->
                val selected = lang == currentLanguage
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(20.dp),
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { scope.launch { prefs.setAppLanguage(lang) } }
                        .testTag("language_option_${lang.code}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) colors.accentSoft else colors.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${lang.englishName} (${lang.code.uppercase()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackupSettingsScreen(
    backupManager: BackupManager,
    favoritesCount: Int,
    historyCount: Int,
    playlistsCount: Int,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportToUri(uri, openDestError = s.backupOpenDestFailed)
                    .onSuccess { count ->
                        Toast.makeText(
                            context,
                            formatLocalized(s.backupExportedFmt, count),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            it.message ?: s.backupExportFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.importFromUri(uri, merge = true, readError = s.backupReadFailed)
                    .onSuccess { b ->
                        Toast.makeText(
                            context,
                            formatLocalized(s.backupImportedFmt, b.favorites.size, b.playlists.size),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            it.message ?: s.backupImportFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_backup_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryBackup,
                subtitle = formatLocalized(s.backupSummaryFmt, favoritesCount, playlistsCount, historyCount),
                onBack = onBack,
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = s.backupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = s.backupDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("orbitune-backup.json") },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_button"),
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.exportLabel)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_button"),
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.importLabel)
                        }
                    }
                }
            }
        }

        item {
            var cacheBytes by remember { mutableStateOf(0L) }
            var cacheRefreshTick by remember { mutableStateOf(0) }
            LaunchedEffect(cacheRefreshTick) {
                cacheBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    computeOrbiTuneTempCacheBytes(context)
                }
            }
            val sizeLabel = remember(cacheBytes) {
                android.text.format.Formatter.formatShortFileSize(context, cacheBytes)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = s.cacheCleanerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatLocalized(s.cacheCleanerSizeFmt, sizeLabel),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = s.cacheCleanerDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    clearOrbiTuneTempCache(context)
                                }
                                cacheRefreshTick++
                                Toast.makeText(context, s.cacheCleanerCleanedToast, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cache_cleaner_button"),
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.cacheCleanerCleanAction)
                    }
                }
            }
        }
    }
}

private fun folderSizeBytes(dir: java.io.File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.listFiles()?.sumOf { folderSizeBytes(it) } ?: 0L
}

private fun computeOrbiTuneTempCacheBytes(context: android.content.Context): Long {
    val imgCache = java.io.File(context.cacheDir, "image_cache")
    val sharedCards = java.io.File(context.cacheDir, "shared_cards")
    return folderSizeBytes(imgCache) + folderSizeBytes(sharedCards)
}

private fun clearOrbiTuneTempCache(context: android.content.Context) {
    runCatching { java.io.File(context.cacheDir, "image_cache").deleteRecursively() }
    runCatching { java.io.File(context.cacheDir, "shared_cards").deleteRecursively() }
}
