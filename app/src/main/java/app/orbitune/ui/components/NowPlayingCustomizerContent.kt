package app.orbitune.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.io.FileOutputStream
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.orbitune.data.model.AppearancePreset
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.PlayerFontManager
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class CustomizerPopupKind {
    PRESETS,
    COVER_STYLE,
    SEEKBAR_STYLE,
    FONT_PICKER,
    TEXT_WEIGHT,
    MAIN_TEXT_SIZE,
    LANDSCAPE_SIDE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingCustomizerBottomSheet(
    prefs: OrbiTunePreferences,
    config: NowPlayingConfig,
    onOpenLyricsSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = s.customizePlayerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                TextButton(onClick = onDismiss) {
                    Text(s.close)
                }
            }

            NowPlayingCustomizerSections(
                prefs = prefs,
                config = config,
                onOpenLyricsSettings = if (onOpenLyricsSettings != null) {
                    {
                        onDismiss()
                        onOpenLyricsSettings()
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
fun NowPlayingCustomizerSections(
    prefs: OrbiTunePreferences,
    config: NowPlayingConfig,
    onOpenLyricsSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var activePopup by remember { mutableStateOf<CustomizerPopupKind?>(null) }
    var pendingFontTarget by remember { mutableStateOf<PlayerFontPreset?>(null) }
    var fontReloadVersion by remember { mutableIntStateOf(0) }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val dst = File(context.filesDir, "now_playing_wallpaper_${System.currentTimeMillis()}.jpg")
            context.filesDir.listFiles { f -> f.name.startsWith("now_playing_wallpaper_") }
                ?.forEach { it.delete() }
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dst).use { output -> input.copyTo(output) }
            } ?: error("Cannot read image")
            dst.toURI().toString()
        }.onSuccess { savedUri ->
            scope.launch { prefs.updateNowPlayingConfig(config.copy(customWallpaperUri = savedUri)) }
        }.onFailure {
            Toast.makeText(context, s.customWallpaperFailedToast, Toast.LENGTH_SHORT).show()
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val targetPreset = pendingFontTarget
        pendingFontTarget = null
        if (uri == null) return@rememberLauncherForActivityResult
        PlayerFontManager.importCustomFont(context, uri, targetPreset)
            .onSuccess { imported ->
                fontReloadVersion++
                scope.launch {
                    val updated = if (targetPreset != null && targetPreset != PlayerFontPreset.CUSTOM) {
                        config.copy(fontPreset = targetPreset)
                    } else {
                        config.copy(
                            fontPreset = PlayerFontPreset.CUSTOM,
                            customFontPath = imported.path,
                            customFontName = imported.displayName,
                        )
                    }
                    prefs.updateNowPlayingConfig(updated)
                }
                Toast.makeText(
                    context,
                    formatLocalized(s.fontImportSuccessFmt, imported.displayName),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            .onFailure {
                Toast.makeText(context, s.fontImportFailed, Toast.LENGTH_LONG).show()
            }
    }

    fun launchFontPickerFor(target: PlayerFontPreset?) {
        pendingFontTarget = target
        fontPickerLauncher.launch(
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-opentype",
                "application/octet-stream",
                "*/*",
            ),
        )
    }

    val activeFontSummary = if (config.fontPreset == PlayerFontPreset.CUSTOM && !config.customFontName.isNullOrBlank()) {
        config.customFontName
    } else {
        s.fontPresetLabel(config.fontPreset)
    }

    // Grouped sleek clickable summary rows that open Pop-Up dialogs cleanly
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceElevated,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CustomizerTriggerRow(
                icon = Icons.Filled.AutoAwesome,
                iconTint = Color(0xFFFF9F0A),
                title = s.appearancePresetsTitle,
                currentValue = s.tapToSelectOption,
                testTag = "customizer_open_presets",
                onClick = { activePopup = CustomizerPopupKind.PRESETS },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.Image,
                iconTint = Color(0xFF5A9DF8),
                title = s.coverStyleTitle,
                currentValue = s.coverStyleLabel(config.nowPlayingCoverStyle),
                testTag = "customizer_open_cover_style",
                onClick = { activePopup = CustomizerPopupKind.COVER_STYLE },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.GraphicEq,
                iconTint = Color(0xFF34C759),
                title = s.seekBarStyleTitle,
                currentValue = s.seekBarStyleLabel(config.seekBarStyle),
                testTag = "customizer_open_seekbar_style",
                onClick = { activePopup = CustomizerPopupKind.SEEKBAR_STYLE },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.FontDownload,
                iconTint = Color(0xFFBF5AF2),
                title = s.playerFontTitle,
                currentValue = activeFontSummary,
                testTag = "customizer_open_font_picker",
                onClick = { activePopup = CustomizerPopupKind.FONT_PICKER },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.FormatBold,
                iconTint = Color(0xFFFF375F),
                title = s.textWeightTitle,
                currentValue = "${s.fontWeightLabel(config.fontWeightLevel)} (${config.fontWeightLevel})",
                testTag = "customizer_open_text_weight",
                onClick = { activePopup = CustomizerPopupKind.TEXT_WEIGHT },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.FormatSize,
                iconTint = Color(0xFF64D2FF),
                title = s.mainTextSizeTitle,
                currentValue = formatLocalized(s.textSizeFmt, (config.mainTextScale * 100f).roundToInt()),
                testTag = "customizer_open_main_text_size",
                onClick = { activePopup = CustomizerPopupKind.MAIN_TEXT_SIZE },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
            CustomizerTriggerRow(
                icon = Icons.Filled.ScreenRotation,
                iconTint = Color(0xFF30D158),
                title = s.landscapeLyricsSideTitle,
                currentValue = s.landscapeSideLabel(config.landscapeLyricsSide),
                testTag = "customizer_open_landscape_side",
                onClick = { activePopup = CustomizerPopupKind.LANDSCAPE_SIDE },
            )
        }
    }

    // Bottom Blur Toggle
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.BlurOn, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = s.bottomBlurTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.bottomBlurDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = config.bottomBlurEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { prefs.updateNowPlayingConfig(config.copy(bottomBlurEnabled = enabled)) }
                },
                modifier = Modifier.testTag("bottom_blur_switch"),
            )
        }
    }

    if (onOpenLyricsSettings != null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenLyricsSettings),
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceElevated,
        ) {
            CustomizerTriggerRow(
                icon = Icons.Filled.Lyrics,
                iconTint = colors.accent,
                title = s.settingsCategoryLyrics,
                currentValue = s.lyricsSettingsDesc,
                testTag = "customizer_open_lyrics_settings",
                onClick = onOpenLyricsSettings,
            )
        }
    }

    // Custom Photo Wallpaper (Zero-Permission Photo Picker)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.customWallpaperTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.customWallpaperDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        wallpaperPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_custom_wallpaper_button"),
                ) {
                    Text(s.customWallpaperPickAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!config.customWallpaperUri.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            context.filesDir.listFiles { f -> f.name.startsWith("now_playing_wallpaper_") }
                                ?.forEach { it.delete() }
                            scope.launch { prefs.updateNowPlayingConfig(config.copy(customWallpaperUri = null)) }
                        },
                        modifier = Modifier.testTag("clear_custom_wallpaper_button"),
                    ) {
                        Text(s.clear)
                    }
                }
            }
        }
    }

    // Haptic Bass Pulse
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Vibration, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = s.hapticBassPulseTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.hapticBassPulseDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = config.hapticBassPulseEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { prefs.updateNowPlayingConfig(config.copy(hapticBassPulseEnabled = enabled)) }
                },
                modifier = Modifier.testTag("haptic_bass_pulse_switch"),
            )
        }
    }

    // --- Pop-Up Dialogs ---
    when (activePopup) {
        CustomizerPopupKind.PRESETS -> {
            CustomizerSelectionDialog(
                title = s.appearancePresetsTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearancePreset.entries.forEach { preset ->
                        DialogChoiceCard(
                            title = s.appearancePresetLabel(preset),
                            selected = false,
                            testTag = "preset_${preset.name.lowercase()}",
                            onClick = {
                                scope.launch { prefs.applyAppearancePreset(preset, config) }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }

        CustomizerPopupKind.COVER_STYLE -> {
            CustomizerSelectionDialog(
                title = s.coverStyleTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NowPlayingCoverStyle.entries.forEach { style ->
                        val selected = config.nowPlayingCoverStyle == style
                        DialogChoiceCard(
                            title = s.coverStyleLabel(style),
                            selected = selected,
                            testTag = "cover_style_${style.name.lowercase()}",
                            onClick = {
                                scope.launch { prefs.updateNowPlayingConfig(config.copy(nowPlayingCoverStyle = style)) }
                                activePopup = null
                            },
                        )
                    }
                }
            }
        }

        CustomizerPopupKind.SEEKBAR_STYLE -> {
            CustomizerSelectionDialog(
                title = s.seekBarStyleTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SeekBarStyle.entries.forEach { style ->
                        val selected = config.seekBarStyle == style
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.accent else colors.divider,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    scope.launch { prefs.updateNowPlayingConfig(config.copy(seekBarStyle = style)) }
                                    activePopup = null
                                }
                                .testTag("seekbar_style_${style.name.lowercase()}"),
                            color = if (selected) colors.accentSoft else colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = s.seekBarStyleLabel(style),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF141B29))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    StyledPlayerSeekBar(
                                        style = style,
                                        positionMs = 62_000L,
                                        durationMs = 150_000L,
                                        isPlaying = false,
                                        spectrumBands = emptyList(),
                                        onSeekTo = {},
                                        interactive = false,
                                        barHeight = 22.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CustomizerPopupKind.FONT_PICKER -> {
            CustomizerSelectionDialog(
                title = s.playerFontTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PlayerFontPreset.entries.forEach { preset ->
                        val selected = config.fontPreset == preset
                        val resolved = remember(preset, config.fontWeightLevel, config.customFontPath, fontReloadVersion) {
                            PlayerFontManager.resolveFont(
                                context = context,
                                preset = preset,
                                weightLevel = config.fontWeightLevel,
                                customFontPath = config.customFontPath,
                            )
                        }
                        val isBuiltinSpecial = preset.resKey != null

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.accent else colors.divider,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (preset == PlayerFontPreset.CUSTOM && config.customFontPath.isNullOrBlank()) {
                                        launchFontPickerFor(PlayerFontPreset.CUSTOM)
                                    } else {
                                        scope.launch { prefs.updateNowPlayingConfig(config.copy(fontPreset = preset)) }
                                        activePopup = null
                                    }
                                }
                                .testTag("font_preset_${preset.name.lowercase()}"),
                            color = if (selected) colors.accentSoft else colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.fontPresetLabel(preset),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                        )
                                        val statusText = when {
                                            preset == PlayerFontPreset.CUSTOM && !config.customFontName.isNullOrBlank() ->
                                                formatLocalized(s.fontUsingFileFmt, config.customFontName)
                                            preset == PlayerFontPreset.CUSTOM ->
                                                s.fontPickCustomAction
                                            isBuiltinSpecial && resolved.hasInstalledAsset ->
                                                s.fontInstalledBadge
                                            isBuiltinSpecial ->
                                                formatLocalized(s.fontFallbackNoticeFmt, preset.resKey.orEmpty())
                                            else -> null
                                        }
                                        if (!statusText.isNullOrBlank()) {
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (resolved.hasInstalledAsset) colors.accent else colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (preset == PlayerFontPreset.CUSTOM || (isBuiltinSpecial && !resolved.hasInstalledAsset)) {
                                            OutlinedButton(
                                                onClick = { launchFontPickerFor(preset) },
                                                modifier = Modifier.height(30.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                            ) {
                                                Icon(
                                                    Icons.Filled.FileUpload,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (preset == PlayerFontPreset.CUSTOM) s.fontPickCustomAction else s.fontAssignToPresetAction,
                                                    fontSize = 11.sp,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.background.copy(alpha = 0.72f))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = s.fontPreviewSample,
                                        fontFamily = resolved.fontFamily,
                                        fontWeight = resolved.fontWeight,
                                        fontSize = 15.sp,
                                        color = colors.textPrimary,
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

        CustomizerPopupKind.TEXT_WEIGHT -> {
            CustomizerSelectionDialog(
                title = s.textWeightTitle,
                onDismiss = { activePopup = null },
            ) {
                val activeResolved = PlayerFontManager.resolveFont(context, config)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerFontManager.supportedWeightLevels.forEach { weightVal ->
                        val selected = config.fontWeightLevel == weightVal
                        val previewWeight = FontWeight(weightVal)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.accent else colors.divider,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    scope.launch { prefs.updateNowPlayingConfig(config.copy(fontWeightLevel = weightVal)) }
                                    activePopup = null
                                }
                                .testTag("font_weight_$weightVal"),
                            color = if (selected) colors.accentSoft else colors.surfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${s.fontWeightLabel(weightVal)} ($weightVal)",
                                    fontFamily = activeResolved.fontFamily,
                                    fontWeight = previewWeight,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CustomizerPopupKind.MAIN_TEXT_SIZE -> {
            CustomizerSelectionDialog(
                title = s.mainTextSizeTitle,
                onDismiss = { activePopup = null },
            ) {
                val resolved = PlayerFontManager.resolveFont(context, config)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = formatLocalized(s.textSizeFmt, (config.mainTextScale * 100f).roundToInt()),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                    Slider(
                        value = config.mainTextScale.coerceIn(0.85f, 1.25f),
                        onValueChange = { scale ->
                            scope.launch { prefs.updateNowPlayingConfig(config.copy(mainTextScale = scale)) }
                        },
                        valueRange = 0.85f..1.25f,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.background)
                            .padding(14.dp),
                    ) {
                        Column {
                            Text(
                                text = s.diSampleSongTitle,
                                fontFamily = resolved.fontFamily,
                                fontWeight = resolved.fontWeight,
                                fontSize = (20f * config.mainTextScale).sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = s.diSampleSongArtist,
                                fontFamily = resolved.fontFamily,
                                fontSize = (14f * config.mainTextScale).sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        CustomizerPopupKind.LANDSCAPE_SIDE -> {
            CustomizerSelectionDialog(
                title = s.landscapeLyricsSideTitle,
                onDismiss = { activePopup = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LandscapeLyricsSide.entries.forEach { side ->
                        val selected = config.landscapeLyricsSide == side
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.accent else colors.divider,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    scope.launch { prefs.updateNowPlayingConfig(config.copy(landscapeLyricsSide = side)) }
                                    activePopup = null
                                }
                                .testTag("landscape_side_${side.name.lowercase()}"),
                            color = if (selected) colors.accentSoft else colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                                        contentDescription = null,
                                        tint = if (selected) colors.accent else colors.textSecondary,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = s.landscapeSideLabel(side),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        null -> Unit
    }
}

@Composable
internal fun CustomizerTriggerRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    currentValue: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = currentValue,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
        )
    }
}

@Composable
internal fun CustomizerSelectionDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                content()
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(s.close)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DialogChoiceCard(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.divider,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) colors.accentSoft else colors.surfaceElevated,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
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
            if (selected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
