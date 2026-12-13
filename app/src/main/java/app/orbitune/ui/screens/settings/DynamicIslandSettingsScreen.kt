package app.orbitune.ui.screens.settings

import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orbitune.R
import app.orbitune.data.model.LyricsState
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.overlay.ButtonStyle
import app.orbitune.overlay.CardLayout
import app.orbitune.overlay.CoverPalette
import app.orbitune.overlay.CoverShape
import app.orbitune.overlay.EqColor
import app.orbitune.overlay.EqStyle
import app.orbitune.overlay.GlowColor
import app.orbitune.overlay.IslandColors
import app.orbitune.overlay.IslandConfig
import app.orbitune.overlay.IslandFrame
import app.orbitune.overlay.IslandGeometry
import app.orbitune.overlay.IslandPreset
import app.orbitune.overlay.IslandRenderer
import app.orbitune.overlay.IslandStyle
import app.orbitune.overlay.LongPressAction
import app.orbitune.overlay.PillContent
import app.orbitune.overlay.PositionMode
import app.orbitune.overlay.SystemDynamicIslandController
import app.orbitune.overlay.TapAction
import app.orbitune.overlay.canDrawSystemOverlays
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.CustomizerSelectionDialog
import app.orbitune.ui.components.CustomizerTriggerRow
import app.orbitune.ui.components.DialogChoiceCard
import app.orbitune.ui.components.DynamicIslandOrbiTunePreviews
import app.orbitune.ui.components.IslandPreviewPhoneBox
import app.orbitune.ui.components.sampleIslandCover
import app.orbitune.ui.theme.LocalOrbiTuneColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class IslandSettingsPopup {
    LOOK,
    PILL,
    CARD,
    BEHAVIOUR,
    POSITION_SLIDERS,
}

private enum class IslandColorSlot(val titleRes: Int, val allowAuto: Boolean) {
    CUSTOM_TOP(R.string.island_top_color, false),
    CUSTOM_BOTTOM(R.string.island_bottom_color, false),
    TEXT(R.string.island_text_color, true),
    ACCENT(R.string.island_accent_color, true),
    BORDER(R.string.island_border_color, true),
}

@Composable
fun DynamicIslandSettingsScreen(
    prefs: OrbiTunePreferences,
    islandConfig: IslandConfig,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    bottomContentPadding: Dp,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: () -> Unit = {},
    spectrumBands: List<Float> = emptyList(),
    onOpenFloatingLyricsSettings: () -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasOverlayPerm by remember { mutableStateOf(canDrawSystemOverlays(context)) }
    var draft by remember { mutableStateOf<IslandConfig?>(null) }
    val cfg = draft ?: islandConfig

    var activePopup by remember { mutableStateOf<IslandSettingsPopup?>(null) }
    var colorSlot by remember { mutableStateOf<IslandColorSlot?>(null) }
    var showPlaceEditor by remember { mutableStateOf(false) }

    fun commit(transform: (IslandConfig) -> IslandConfig) {
        draft = null
        scope.launch { prefs.updateIslandConfig(transform) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = canDrawSystemOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

    val activePreset = remember(cfg) {
        IslandPreset.entries.firstOrNull { it.applyTo(cfg) == cfg }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_dynamic_island_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = stringResource(R.string.island_title),
                subtitle = stringResource(R.string.island_show_sub),
                onBack = onBack,
            )
        }

        // System Overlay Permission Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (hasOverlayPerm) colors.accent.copy(alpha = 0.5f) else colors.divider,
                        shape = RoundedCornerShape(22.dp),
                    ),
                shape = RoundedCornerShape(22.dp),
                color = if (hasOverlayPerm) colors.accentSoft else colors.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasOverlayPerm) Icons.Filled.CheckCircle else Icons.Filled.Layers,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.island_permission),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    if (hasOverlayPerm) R.string.island_permission_ok else R.string.island_permission_missing,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    if (!hasOverlayPerm) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("di_grant_overlay_button"),
                        ) {
                            Text(stringResource(R.string.island_permission))
                        }
                    }
                }
            }
        }

        // Master Enable Toggle
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.island_show),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.island_show_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { on ->
                            commit { it.copy(enabled = on) }
                            if (on && !canDrawSystemOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        modifier = Modifier.testTag("di_enable_switch"),
                    )
                }
            }
        }

        // Presets Strip
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(vertical = 14.dp)) {
                    Text(
                        text = stringResource(activePreset?.let(::presetLabelRes) ?: R.string.island_preset_custom),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Text(
                        text = stringResource(R.string.island_presets_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IslandPreset.entries.forEach { preset ->
                            val selected = preset == activePreset
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) colors.accent else colors.surfaceElevated)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(50),
                                    )
                                    .clickable {
                                        commit { current -> preset.applyTo(current) }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                                    .testTag("di_preset_${preset.name.lowercase()}"),
                            ) {
                                Text(
                                    text = stringResource(presetLabelRes(preset)),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Interactive Previews (On screen morph pill <-> card + Interactive Expanded Card)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.island_group_preview),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DynamicIslandOrbiTunePreviews(
                        cfg = cfg,
                        playerState = playerState,
                        lyricsState = lyricsState,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        spectrumBands = spectrumBands,
                    )
                }
            }
        }

        // Clean Pop-Up Customization Sections
        item {
            SettingsGroupCard {
                CustomizerTriggerRow(
                    icon = Icons.Filled.Style,
                    iconTint = Color(0xFF5A9DF8),
                    title = stringResource(R.string.island_group_look),
                    currentValue = "${styleTitle(cfg.style)} • ${cfg.roundness.roundToInt()}% • ${cfg.opacity.roundToInt()}%",
                    testTag = "di_open_look_popup",
                    onClick = { activePopup = IslandSettingsPopup.LOOK },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.GraphicEq,
                    iconTint = Color(0xFF34C759),
                    title = stringResource(R.string.island_group_pill),
                    currentValue = "${contentTitle(cfg.content)} • ${cfg.pillWidth.roundToInt()}×${cfg.pillHeight.roundToInt()} dp",
                    testTag = "di_open_pill_popup",
                    onClick = { activePopup = IslandSettingsPopup.PILL },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.AspectRatio,
                    iconTint = Color(0xFFBF5AF2),
                    title = stringResource(R.string.island_group_card),
                    currentValue = "${layoutTitle(cfg.layout)} • ${cfg.cardWidth.roundToInt()} dp",
                    testTag = "di_open_card_popup",
                    onClick = { activePopup = IslandSettingsPopup.CARD },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.TouchApp,
                    iconTint = Color(0xFFFF9F0A),
                    title = stringResource(R.string.island_group_behaviour),
                    currentValue = "${tapTitle(cfg.tap)} • ${stringResource(R.string.island_seconds, cfg.autoClose.roundToInt())}",
                    testTag = "di_open_behaviour_popup",
                    onClick = { activePopup = IslandSettingsPopup.BEHAVIOUR },
                )
            }
        }

        // Position, Visual Placer & Camera Cutout Tools
        item {
            SettingsGroupCard {
                CustomizerTriggerRow(
                    icon = Icons.Filled.OpenWith,
                    iconTint = Color(0xFF64D2FF),
                    title = stringResource(R.string.island_place),
                    currentValue = stringResource(R.string.island_place_sub),
                    testTag = "di_open_place_editor",
                    onClick = { showPlaceEditor = true },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.Tune,
                    iconTint = Color(0xFFFF375F),
                    title = stringResource(R.string.island_group_position),
                    currentValue = "${horizontalPosText(cfg.x)} • ${stringResource(R.string.island_dp, cfg.distance.roundToInt())}",
                    testTag = "di_open_position_popup",
                    onClick = { activePopup = IslandSettingsPopup.POSITION_SLIDERS },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.CameraFront,
                    iconTint = Color(0xFF5E5CE6),
                    title = stringResource(R.string.island_fit_front_camera),
                    currentValue = stringResource(R.string.island_fit_front_camera_sub),
                    testTag = "di_fit_camera_button",
                    onClick = {
                        fitIslandToCamera(context, cfg) { updated -> commit { updated } }
                    },
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                CustomizerTriggerRow(
                    icon = Icons.Filled.Restore,
                    iconTint = colors.textSecondary,
                    title = stringResource(R.string.island_reset_position),
                    currentValue = stringResource(R.string.island_reset_position_sub),
                    testTag = "di_reset_position_button",
                    onClick = {
                        commit { it.copy(x = 0f, distance = 6f, shift = 0f, landX = Float.NaN, landDistance = Float.NaN) }
                    },
                )
            }
        }

        // Gestures Info & Reset All
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.island_group_gestures),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.SwipeUp,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.island_help_swipe),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Album,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.island_help_card),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                CustomizerTriggerRow(
                    icon = Icons.Filled.Lyrics,
                    iconTint = Color(0xFF0A84FF),
                    title = s.floatingLyricsShortcutTitle,
                    currentValue = s.openAction,
                    testTag = "di_open_floating_lyrics_settings",
                    onClick = onOpenFloatingLyricsSettings,
                )
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    draft = null
                    scope.launch { prefs.resetIslandConfig(keepEnabled = true) }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("di_reset_all_button"),
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("${stringResource(R.string.island_reset_all)} • ${stringResource(R.string.island_reset_all_sub)}")
            }
        }
    }

    // ---- Pop-Up Dialogs --------------------------------------------------------------------------

    when (activePopup) {
        IslandSettingsPopup.LOOK -> {
            CustomizerSelectionDialog(
                title = stringResource(R.string.island_group_look),
                onDismiss = {
                    draft?.let { d -> commit { d } }
                    activePopup = null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.island_style),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    IslandStyle.entries.forEach { st ->
                        DialogChoiceCard(
                            title = styleTitle(st),
                            subtitle = styleDescText(st),
                            selected = cfg.style == st,
                            testTag = "di_style_${st.name.lowercase()}",
                            onClick = { commit { it.copy(style = st) } },
                        )
                    }

                    HorizontalDivider(color = colors.divider)

                    PopupSliderRow(
                        label = stringResource(R.string.island_roundness),
                        valueText = "${cfg.roundness.roundToInt()}%",
                        value = cfg.roundness,
                        range = 0f..100f,
                        onDrag = { draft = cfg.copy(roundness = it) },
                        onDone = { v -> commit { it.copy(roundness = v) } },
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_opacity),
                        valueText = "${cfg.opacity.roundToInt()}%",
                        value = cfg.opacity,
                        range = 60f..100f,
                        onDrag = { draft = cfg.copy(opacity = it) },
                        onDone = { v -> commit { it.copy(opacity = v) } },
                    )

                    if (cfg.style == IslandStyle.LIQUID) {
                        PopupSliderRow(
                            label = stringResource(R.string.island_cover_blur),
                            valueText = "${cfg.coverBlur.roundToInt()}%",
                            value = cfg.coverBlur,
                            range = 0f..100f,
                            onDrag = { draft = cfg.copy(coverBlur = it) },
                            onDone = { v -> commit { it.copy(coverBlur = v) } },
                        )
                    }
                    if (cfg.style == IslandStyle.LIQUID || cfg.style == IslandStyle.GLASS) {
                        PopupSliderRow(
                            label = stringResource(R.string.island_shine),
                            valueText = "${cfg.shine.roundToInt()}%",
                            value = cfg.shine,
                            range = 0f..100f,
                            onDrag = { draft = cfg.copy(shine = it) },
                            onDone = { v -> commit { it.copy(shine = v) } },
                        )
                    }

                    if (cfg.style == IslandStyle.CUSTOM) {
                        PopupColorRow(stringResource(R.string.island_top_color), cfg.customTop) {
                            colorSlot = IslandColorSlot.CUSTOM_TOP
                        }
                        PopupColorRow(stringResource(R.string.island_bottom_color), cfg.customBottom) {
                            colorSlot = IslandColorSlot.CUSTOM_BOTTOM
                        }
                    }

                    PopupColorRow(stringResource(R.string.island_text_color), cfg.textColor) {
                        colorSlot = IslandColorSlot.TEXT
                    }
                    PopupColorRow(
                        label = stringResource(R.string.island_accent_color),
                        colorInt = cfg.accentColor,
                        extraDesc = stringResource(R.string.island_accent_suffix),
                    ) {
                        colorSlot = IslandColorSlot.ACCENT
                    }

                    val borderStops = listOf(-1f, 0f, 1f, 2f, 3f, 4f)
                    val borderIndex = borderStops.indexOfFirst { it == cfg.borderWidth }.coerceAtLeast(0)
                    val borderText = when {
                        cfg.borderWidth < 0f -> stringResource(R.string.island_border_auto)
                        cfg.borderWidth == 0f -> stringResource(R.string.island_border_none)
                        else -> stringResource(R.string.island_dp, cfg.borderWidth.toInt())
                    }
                    PopupSliderRow(
                        label = stringResource(R.string.island_border_width),
                        valueText = borderText,
                        value = borderIndex.toFloat(),
                        range = 0f..5f,
                        steps = 4,
                        onDrag = { v ->
                            draft = cfg.copy(borderWidth = borderStops[v.roundToInt().coerceIn(0, 5)])
                        },
                        onDone = { v ->
                            commit { it.copy(borderWidth = borderStops[v.roundToInt().coerceIn(0, 5)]) }
                        },
                    )
                    if (cfg.borderWidth != 0f) {
                        PopupColorRow(stringResource(R.string.island_border_color), cfg.borderColor) {
                            colorSlot = IslandColorSlot.BORDER
                        }
                    }

                    PopupSwitchRow(
                        label = stringResource(R.string.island_glow),
                        subtitle = stringResource(R.string.island_glow_sub),
                        checked = cfg.glow,
                        onCheckedChange = { on -> commit { it.copy(glow = on) } },
                    )
                    if (cfg.glow) {
                        PopupSliderRow(
                            label = stringResource(R.string.island_glow_intensity),
                            valueText = "${cfg.glowIntensity.roundToInt()}%",
                            value = cfg.glowIntensity,
                            range = 0f..100f,
                            onDrag = { draft = cfg.copy(glowIntensity = it) },
                            onDone = { v -> commit { it.copy(glowIntensity = v) } },
                        )
                        Text(
                            text = stringResource(R.string.island_glow_color),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                        GlowColor.entries.forEach { gc ->
                            val label = when (gc) {
                                GlowColor.COVER -> stringResource(R.string.island_glow_cover)
                                GlowColor.ACCENT -> stringResource(R.string.island_glow_accent)
                                GlowColor.WHITE -> stringResource(R.string.island_white)
                            }
                            DialogChoiceCard(
                                title = label,
                                selected = cfg.glowTint == gc,
                                testTag = "di_glow_${gc.name.lowercase()}",
                                onClick = { commit { it.copy(glowTint = gc) } },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.island_cover_shape),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    CoverShape.entries.forEach { sh ->
                        val label = stringResource(
                            if (sh == CoverShape.CIRCLE) R.string.island_shape_circle else R.string.island_shape_rounded,
                        )
                        DialogChoiceCard(
                            title = label,
                            selected = cfg.shape == sh,
                            testTag = "di_shape_${sh.name.lowercase()}",
                            onClick = { commit { it.copy(shape = sh) } },
                        )
                    }
                    if (cfg.shape == CoverShape.CIRCLE) {
                        PopupSwitchRow(
                            label = stringResource(R.string.island_spin),
                            subtitle = stringResource(R.string.island_spin_sub),
                            checked = cfg.spin,
                            onCheckedChange = { on -> commit { it.copy(spin = on) } },
                        )
                    }
                }
            }
        }

        IslandSettingsPopup.PILL -> {
            CustomizerSelectionDialog(
                title = stringResource(R.string.island_group_pill),
                onDismiss = {
                    draft?.let { d -> commit { d } }
                    activePopup = null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PopupSliderRow(
                        label = stringResource(R.string.island_width),
                        valueText = stringResource(R.string.island_dp, cfg.pillWidth.roundToInt()),
                        value = cfg.pillWidth,
                        range = 80f..320f,
                        onDrag = { draft = cfg.copy(pillWidth = it) },
                        onDone = { v -> commit { it.copy(pillWidth = v.roundToInt().toFloat()) } },
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_height),
                        valueText = stringResource(R.string.island_dp, cfg.pillHeight.roundToInt()),
                        value = cfg.pillHeight,
                        range = 24f..64f,
                        onDrag = { draft = cfg.copy(pillHeight = it) },
                        onDone = { v -> commit { it.copy(pillHeight = v.roundToInt().toFloat()) } },
                    )

                    Text(
                        text = stringResource(R.string.island_mode),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    PositionMode.entries.forEach { pm ->
                        val label = stringResource(
                            if (pm == PositionMode.ATTACHED) R.string.island_mode_attached else R.string.island_mode_floating,
                        )
                        DialogChoiceCard(
                            title = label,
                            selected = cfg.mode == pm,
                            testTag = "di_mode_${pm.name.lowercase()}",
                            onClick = { commit { it.copy(mode = pm) } },
                        )
                    }

                    Text(
                        text = stringResource(R.string.island_content),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    PillContent.entries.forEach { pc ->
                        DialogChoiceCard(
                            title = contentTitle(pc),
                            selected = cfg.content == pc,
                            testTag = "di_content_${pc.name.lowercase()}",
                            onClick = { commit { it.copy(content = pc) } },
                        )
                    }

                    PopupSwitchRow(
                        label = stringResource(R.string.island_fit_camera),
                        checked = cfg.fitCamera,
                        onCheckedChange = { on -> commit { it.copy(fitCamera = on) } },
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_camera_gap),
                        valueText = stringResource(R.string.island_dp, cfg.cameraGap.roundToInt()),
                        value = cfg.cameraGap,
                        range = 16f..80f,
                        onDrag = { draft = cfg.copy(cameraGap = it) },
                        onDone = { v -> commit { it.copy(cameraGap = v.roundToInt().toFloat()) } },
                    )

                    Text(
                        text = stringResource(R.string.island_eq_style),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    listOf(EqStyle.BARS, EqStyle.WAVE, EqStyle.DOTS).forEach { eq ->
                        val label = stringResource(
                            when (eq) {
                                EqStyle.BARS -> R.string.island_eq_bars
                                EqStyle.WAVE -> R.string.island_eq_wave
                                EqStyle.DOTS -> R.string.island_eq_dots
                            },
                        )
                        DialogChoiceCard(
                            title = label,
                            selected = cfg.equalizer == eq,
                            testTag = "di_eq_${eq.name.lowercase()}",
                            onClick = { commit { it.copy(equalizer = eq) } },
                        )
                    }

                    Text(
                        text = stringResource(R.string.island_eq_color),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    EqColor.entries.forEach { ec ->
                        DialogChoiceCard(
                            title = stringResource(if (ec == EqColor.WHITE) R.string.island_white else R.string.island_eq_cover),
                            selected = cfg.eqTint == ec,
                            testTag = "di_eq_color_${ec.name.lowercase()}",
                            onClick = { commit { it.copy(eqTint = ec) } },
                        )
                    }
                }
            }
        }

        IslandSettingsPopup.CARD -> {
            CustomizerSelectionDialog(
                title = stringResource(R.string.island_group_card),
                onDismiss = {
                    draft?.let { d -> commit { d } }
                    activePopup = null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.island_layout),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    CardLayout.entries.forEach { cl ->
                        DialogChoiceCard(
                            title = layoutTitle(cl),
                            subtitle = stringResource(
                                if (cl == CardLayout.ROW) R.string.island_layout_row_desc else R.string.island_layout_card_desc,
                            ),
                            selected = cfg.layout == cl,
                            testTag = "di_layout_${cl.name.lowercase()}",
                            onClick = { commit { it.copy(layout = cl) } },
                        )
                    }

                    PopupSliderRow(
                        label = stringResource(R.string.island_card_width),
                        valueText = stringResource(R.string.island_dp, cfg.cardWidth.roundToInt()),
                        value = cfg.cardWidth,
                        range = 240f..420f,
                        onDrag = { draft = cfg.copy(cardWidth = it) },
                        onDone = { v -> commit { it.copy(cardWidth = v.roundToInt().toFloat()) } },
                    )
                    PopupSwitchRow(
                        label = stringResource(R.string.island_same_roundness),
                        checked = cfg.sameRoundness,
                        onCheckedChange = { on ->
                            commit {
                                if (!on) it.copy(sameRoundness = false, cardRoundness = it.roundness)
                                else it.copy(sameRoundness = true)
                            }
                        },
                    )
                    if (!cfg.sameRoundness) {
                        PopupSliderRow(
                            label = stringResource(R.string.island_card_roundness),
                            valueText = "${cfg.cardRoundness.roundToInt()}%",
                            value = cfg.cardRoundness,
                            range = 0f..100f,
                            onDrag = { draft = cfg.copy(cardRoundness = it) },
                            onDone = { v -> commit { it.copy(cardRoundness = v) } },
                        )
                    }

                    PopupSliderRow(
                        label = stringResource(R.string.island_cover_size),
                        valueText = "${cfg.coverSize.roundToInt()}%",
                        value = cfg.coverSize,
                        range = 70f..140f,
                        onDrag = { draft = cfg.copy(coverSize = it) },
                        onDone = { v -> commit { it.copy(coverSize = v.roundToInt().toFloat()) } },
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_text_size),
                        valueText = "${cfg.textSize.roundToInt()}%",
                        value = cfg.textSize,
                        range = 70f..140f,
                        onDrag = { draft = cfg.copy(textSize = it) },
                        onDone = { v -> commit { it.copy(textSize = v.roundToInt().toFloat()) } },
                    )

                    PopupSwitchRow(
                        label = stringResource(R.string.island_show_artist),
                        checked = cfg.showArtist,
                        onCheckedChange = { on -> commit { it.copy(showArtist = on) } },
                    )
                    PopupSwitchRow(
                        label = stringResource(R.string.island_show_progress),
                        subtitle = stringResource(R.string.island_show_progress_sub),
                        checked = cfg.showProgress && cfg.layout == CardLayout.CARD,
                        enabled = cfg.layout == CardLayout.CARD,
                        onCheckedChange = { on -> commit { it.copy(showProgress = on) } },
                    )
                    PopupSwitchRow(
                        label = stringResource(R.string.island_show_lyrics),
                        checked = cfg.showLyrics,
                        onCheckedChange = { on -> commit { it.copy(showLyrics = on) } },
                    )
                    PopupSwitchRow(
                        label = stringResource(R.string.island_show_buttons),
                        checked = cfg.showButtons,
                        onCheckedChange = { on -> commit { it.copy(showButtons = on) } },
                    )
                    if (cfg.showButtons) {
                        Text(
                            text = stringResource(R.string.island_button_style),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        ButtonStyle.entries.forEach { bs ->
                            DialogChoiceCard(
                                title = stringResource(
                                    if (bs == ButtonStyle.OUTLINE) R.string.island_button_outline else R.string.island_button_filled,
                                ),
                                selected = cfg.buttons == bs,
                                testTag = "di_btn_style_${bs.name.lowercase()}",
                                onClick = { commit { it.copy(buttons = bs) } },
                            )
                        }
                    }
                }
            }
        }

        IslandSettingsPopup.BEHAVIOUR -> {
            CustomizerSelectionDialog(
                title = stringResource(R.string.island_group_behaviour),
                onDismiss = {
                    draft?.let { d -> commit { d } }
                    activePopup = null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PopupSliderRow(
                        label = stringResource(R.string.island_auto_close),
                        valueText = stringResource(R.string.island_seconds, cfg.autoClose.roundToInt()),
                        value = cfg.autoClose,
                        range = 2f..15f,
                        steps = 12,
                        onDrag = { draft = cfg.copy(autoClose = it) },
                        onDone = { v -> commit { it.copy(autoClose = v.roundToInt().toFloat()) } },
                    )

                    Text(
                        text = stringResource(R.string.island_tap),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    TapAction.entries.forEach { ta ->
                        DialogChoiceCard(
                            title = tapTitle(ta),
                            selected = cfg.tap == ta,
                            testTag = "di_tap_${ta.name.lowercase()}",
                            onClick = { commit { it.copy(tap = ta) } },
                        )
                    }

                    Text(
                        text = stringResource(R.string.island_long_press),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    LongPressAction.entries.forEach { la ->
                        DialogChoiceCard(
                            title = stringResource(
                                if (la == LongPressAction.HIDE) R.string.island_long_hide else R.string.island_long_drag,
                            ),
                            selected = cfg.longPress == la,
                            testTag = "di_long_${la.name.lowercase()}",
                            onClick = { commit { it.copy(longPress = la) } },
                        )
                    }

                    PopupSwitchRow(
                        label = stringResource(R.string.island_haptics),
                        checked = cfg.haptics,
                        onCheckedChange = { on -> commit { it.copy(haptics = on) } },
                    )
                }
            }
        }

        IslandSettingsPopup.POSITION_SLIDERS -> {
            CustomizerSelectionDialog(
                title = stringResource(R.string.island_group_position),
                onDismiss = {
                    draft?.let { d -> commit { d } }
                    activePopup = null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PopupSliderRow(
                        label = stringResource(R.string.island_horizontal),
                        valueText = horizontalPosText(cfg.x),
                        value = cfg.x,
                        range = -1f..1f,
                        onDrag = { v -> draft = cfg.copy(x = if (abs(v) < 0.04f) 0f else v) },
                        onDone = { v -> commit { it.copy(x = if (abs(v) < 0.04f) 0f else v) } },
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_shift),
                        valueText = stringResource(R.string.island_dp, cfg.shift.roundToInt()),
                        value = cfg.shift,
                        range = -80f..80f,
                        onDrag = { draft = cfg.copy(shift = it.roundToInt().toFloat()) },
                        onDone = { v -> commit { it.copy(shift = v.roundToInt().toFloat()) } },
                    )

                    val pos = if (cfg.distance <= 0f) 0.5f + cfg.distance / 120f else 0.5f + cfg.distance / 1400f
                    fun fromPos(p: Float): Float {
                        if (abs(p - 0.5f) < 0.02f) return 0f
                        return if (p < 0.5f) (p - 0.5f) * 120f else (p - 0.5f) * 1400f
                    }
                    PopupSliderRow(
                        label = stringResource(R.string.island_distance),
                        valueText = stringResource(R.string.island_dp, cfg.distance.roundToInt()),
                        value = pos.coerceIn(0f, 1f),
                        range = 0f..1f,
                        onDrag = { p -> draft = cfg.copy(distance = fromPos(p).roundToInt().toFloat()) },
                        onDone = { p -> commit { it.copy(distance = fromPos(p).roundToInt().toFloat()) } },
                    )

                    val sizes = listOf(0.85f, 1f, 1.15f)
                    val sizeIndex = sizes.indexOfFirst { abs(it - cfg.size) < 0.01f }.let { if (it < 0) 1 else it }
                    val sizeText = stringResource(
                        listOf(R.string.island_size_small, R.string.island_size_normal, R.string.island_size_large)[sizeIndex],
                    )
                    PopupSliderRow(
                        label = stringResource(R.string.island_size),
                        valueText = sizeText,
                        value = sizeIndex.toFloat(),
                        range = 0f..2f,
                        steps = 1,
                        onDrag = { v -> draft = cfg.copy(size = sizes[v.roundToInt().coerceIn(0, 2)]) },
                        onDone = { v -> commit { it.copy(size = sizes[v.roundToInt().coerceIn(0, 2)]) } },
                    )
                }
            }
        }

        null -> Unit
    }

    // Color Picker Pop-Up
    colorSlot?.let { slot ->
        val cur = when (slot) {
            IslandColorSlot.CUSTOM_TOP -> cfg.customTop
            IslandColorSlot.CUSTOM_BOTTOM -> cfg.customBottom
            IslandColorSlot.TEXT -> cfg.textColor
            IslandColorSlot.ACCENT -> cfg.accentColor
            IslandColorSlot.BORDER -> cfg.borderColor
        }
        IslandColorPickerDialog(
            title = stringResource(slot.titleRes),
            current = cur,
            allowAuto = slot.allowAuto,
            onDismiss = { colorSlot = null },
            onPick = { picked ->
                commit {
                    when (slot) {
                        IslandColorSlot.CUSTOM_TOP -> it.copy(customTop = picked)
                        IslandColorSlot.CUSTOM_BOTTOM -> it.copy(customBottom = picked)
                        IslandColorSlot.TEXT -> it.copy(textColor = picked)
                        IslandColorSlot.ACCENT -> it.copy(accentColor = picked)
                        IslandColorSlot.BORDER -> it.copy(borderColor = picked)
                    }
                }
                colorSlot = null
            },
        )
    }

    // Full-screen Visual Screen Placer
    if (showPlaceEditor) {
        IslandPlaceEditorDialog(
            cfg = cfg,
            onDismiss = { showPlaceEditor = false },
            onSave = { xFrac, distDp ->
                commit { cur ->
                    cur.copy(
                        x = xFrac,
                        distance = if (!cur.attached) distDp else cur.distance,
                        shift = 0f,
                    )
                }
                showPlaceEditor = false
            },
        )
    }
}

private fun fitIslandToCamera(
    context: android.content.Context,
    cfg: IslandConfig,
    onApply: (IslandConfig) -> Unit,
) {
    val hole = SystemDynamicIslandController.cameraHole(context)
    val (sw, sh) = SystemDynamicIslandController.screenSize(context)
    if (hole == null || sw == 0 || hole.top > sh / 4) {
        Toast.makeText(context, R.string.island_no_cutout, Toast.LENGTH_LONG).show()
        return
    }
    val density = context.resources.displayMetrics.density
    val s = cfg.size
    val holeW = hole.width() / density
    val holeH = hole.height() / density
    val width = maxOf(cfg.pillWidth, (holeW + 70f) / s).coerceIn(80f, 320f)
    val height = ((holeH + 8f) / s).coerceIn(24f, 64f)
    val pillW = width * density * s
    val free = (sw - pillW).coerceAtLeast(1f)
    val left = hole.centerX() - pillW / 2f
    val fraction = (left / (free / 2f) - 1f).coerceIn(-1f, 1f)
    val top = hole.top - 4f * density
    val statusBar = SystemDynamicIslandController.statusBarHeight(context)
    val distance = ((top - statusBar) / density).coerceIn(-60f, 700f)

    onApply(
        cfg.copy(
            pillWidth = width.roundToInt().toFloat(),
            pillHeight = height.roundToInt().toFloat(),
            x = fraction,
            distance = distance.roundToInt().toFloat(),
            shift = 0f,
        ),
    )
}

@Composable
private fun PopupSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onDrag: (Float) -> Unit,
    onDone: (Float) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    var local by remember(value) { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
            )
        }
        Slider(
            value = if (dragging) local else value.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                dragging = true
                local = it
                onDrag(it)
            },
            onValueChangeFinished = {
                dragging = false
                onDone(local)
            },
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
            ),
        )
    }
}

@Composable
private fun PopupSwitchRow(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.textPrimary else colors.textSecondary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun PopupColorRow(
    label: String,
    colorInt: Int,
    extraDesc: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val valueStr = if (colorInt == 0) {
        stringResource(R.string.island_auto)
    } else {
        String.format("#%06X", colorInt and 0xFFFFFF)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = if (extraDesc != null) "$valueStr · $extraDesc" else valueStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
        if (colorInt != 0) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(colorInt))
                    .border(1.5.dp, colors.divider, CircleShape),
            )
        }
    }
}

private val ISLAND_COLOR_SWATCHES = listOf(
    0xFFFFFFFF,
    0xFF111114,
    0xFF8E8E93,
    0xFFFF453A,
    0xFFFF9F0A,
    0xFFFFD60A,
    0xFF30D158,
    0xFF22E6FF,
    0xFF0A84FF,
    0xFF5E5CE6,
    0xFFBF5AF2,
    0xFFFF375F,
).map { it.toInt() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslandColorPickerDialog(
    title: String,
    current: Int,
    allowAuto: Boolean,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val start = if (current == 0) 0xFF0A84FF.toInt() else current
    val hsv = remember(start) { FloatArray(3).also { AColor.colorToHSV(start, it) } }
    var hue by remember(start) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(start) { mutableFloatStateOf(hsv[1]) }
    var value by remember(start) { mutableFloatStateOf(hsv[2]) }
    val color = AColor.HSVToColor(floatArrayOf(hue, sat, value))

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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ISLAND_COLOR_SWATCHES.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(1.dp, colors.divider, CircleShape)
                                .clickable {
                                    AColor.colorToHSV(swatch, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(color))
                        .border(1.dp, colors.divider, RoundedCornerShape(12.dp)),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.island_hue), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text(stringResource(R.string.island_saturation), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text(stringResource(R.string.island_brightness), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (allowAuto) {
                        TextButton(onClick = { onPick(0) }) {
                            Text(stringResource(R.string.island_use_auto))
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.island_cancel))
                    }
                    TextButton(onClick = { onPick(color or 0xFF000000.toInt()) }) {
                        Text(stringResource(R.string.island_ok))
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandPlaceEditorDialog(
    cfg: IslandConfig,
    onDismiss: () -> Unit,
    onSave: (Float, Float) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalOrbiTuneColors.current
    val density = LocalDensity.current.density
    val renderer = remember(density) { IslandRenderer(density) }
    val (sw, sh) = remember(context) {
        SystemDynamicIslandController.screenSize(context).let {
            if (it.first <= 0 || it.second <= 0) 1080 to 2400 else it
        }
    }
    val status = remember(context, density) {
        SystemDynamicIslandController.statusBarHeight(context).takeIf { it > 0 } ?: (24f * density).toInt()
    }
    val hole = remember(context, sh) {
        SystemDynamicIslandController.cameraHole(context)?.takeIf { it.top < sh / 4f }
    }
    val cover = remember { sampleIslandCover() }
    val palette = remember(cover) { CoverPalette.of(cover) }
    val dark = !colors.isLight
    val appAccent = colors.accent.toArgb()

    var center by remember { mutableStateOf<Offset?>(null) }
    val frame = remember { IslandFrame() }
    val base = IslandGeometry(cfg.copy(shift = 0f), density, sw, sh, status, false)

    fun snapped(c: Offset): Offset {
        var x = c.x
        var y = c.y
        if (hole != null && abs(x - hole.centerX()) < sw * 0.05f) {
            x = hole.centerX()
            if (abs(y - hole.centerY()) < 24f * density) y = hole.centerY()
        } else if (abs(x - sw / 2f) < sw * 0.05f) {
            x = sw / 2f
        }
        return Offset(x, y)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.island_place),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.island_place_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            IslandPreviewPhoneBox(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .aspectRatio(sw.toFloat() / sh.toFloat(), matchHeightConstraintsFirst = true)
                    .align(Alignment.CenterHorizontally),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { o ->
                                center = Offset(o.x / size.width * sw, o.y / size.height * sh)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                center = Offset(change.position.x / size.width * sw, change.position.y / size.height * sh)
                            }
                        },
                ) {
                    val scale = size.width / sw
                    val c = center?.let(::snapped)
                    val top = c?.let { (it.y - base.pillH / 2f).coerceAtLeast(0f) }
                    val geo = IslandGeometry(
                        cfg,
                        density,
                        sw,
                        sh,
                        status,
                        false,
                        centerX = c?.x,
                        topOverride = if (cfg.attached) null else top,
                    )
                    if (c != null && c.x == sw / 2f) {
                        drawLine(
                            color = Color(0x66FFFFFF),
                            start = Offset(size.width / 2f, 0f),
                            end = Offset(size.width / 2f, size.height),
                            strokeWidth = 1.5f * density,
                        )
                    }
                    drawRect(
                        color = Color(0x2EFFFFFF),
                        topLeft = Offset(0f, status * scale),
                        size = Size(size.width, 1f * density),
                    )
                    if (hole != null) {
                        drawCircle(
                            color = Color(0xFF050506),
                            radius = max(3f * density, min(hole.width(), hole.height()) / 2f * scale),
                            center = Offset(hole.centerX() * scale, hole.centerY() * scale),
                        )
                    }
                    frame.morph = 0f
                    frame.cover = cover
                    frame.eqLevel = 0f
                    frame.colors = IslandColors.resolve(cfg, palette, dark, appAccent)
                    frame.title = ""
                    frame.now = SystemClock.uptimeMillis()
                    drawIntoCanvas { cv ->
                        cv.nativeCanvas.save()
                        cv.nativeCanvas.scale(scale, scale)
                        renderer.draw(cv.nativeCanvas, geo, frame, 0f, 0f, 1f)
                        cv.nativeCanvas.restore()
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.island_cancel), color = colors.textPrimary)
                }
                TextButton(
                    onClick = {
                        val c = center?.let(::snapped) ?: return@TextButton onDismiss()
                        val free = (sw - base.pillW).coerceAtLeast(1f)
                        val fraction = ((c.x - base.pillW / 2f) / (free / 2f) - 1f).coerceIn(-1f, 1f)
                        val top = (c.y - base.pillH / 2f).coerceAtLeast(0f)
                        val distance = ((top - status) / density).coerceIn(-60f, 700f)
                        onSave(fraction, distance.roundToInt().toFloat())
                    },
                ) {
                    Text(stringResource(R.string.island_ok), color = colors.accent)
                }
            }
        }
    }
}

private fun presetLabelRes(preset: IslandPreset): Int = when (preset) {
    IslandPreset.IPHONE -> R.string.island_preset_iphone
    IslandPreset.GLASS -> R.string.island_preset_glass
    IslandPreset.COLORFUL -> R.string.island_preset_colorful
    IslandPreset.MINIMAL -> R.string.island_preset_minimal
    IslandPreset.LIQUID -> R.string.island_preset_liquid
    IslandPreset.NEON -> R.string.island_preset_neon
}

@Composable
private fun styleTitle(s: IslandStyle): String = stringResource(
    when (s) {
        IslandStyle.CLASSIC -> R.string.island_style_classic
        IslandStyle.GLASS -> R.string.island_style_glass
        IslandStyle.COVER -> R.string.island_style_cover
        IslandStyle.LIGHT -> R.string.island_style_light
        IslandStyle.LIQUID -> R.string.island_style_liquid
        IslandStyle.CUSTOM -> R.string.island_style_custom
    },
)

@Composable
private fun styleDescText(s: IslandStyle): String = stringResource(
    when (s) {
        IslandStyle.CLASSIC -> R.string.island_style_classic_desc
        IslandStyle.GLASS -> R.string.island_style_glass_desc
        IslandStyle.COVER -> R.string.island_style_cover_desc
        IslandStyle.LIGHT -> R.string.island_style_light_desc
        IslandStyle.LIQUID -> R.string.island_style_liquid_desc
        IslandStyle.CUSTOM -> R.string.island_style_custom_desc
    },
)

@Composable
private fun contentTitle(c: PillContent): String = stringResource(
    when (c) {
        PillContent.COVER_EQ -> R.string.island_content_cover_eq
        PillContent.COVER -> R.string.island_content_cover
        PillContent.EQ -> R.string.island_content_eq
        PillContent.COVER_TITLE -> R.string.island_content_title
        PillContent.COVER_LYRIC -> R.string.island_content_lyric
        PillContent.LYRIC -> R.string.island_content_lyric_only
    },
)

@Composable
private fun layoutTitle(l: CardLayout): String = stringResource(
    if (l == CardLayout.ROW) R.string.island_layout_row else R.string.island_layout_card,
)

@Composable
private fun tapTitle(t: TapAction): String = stringResource(
    when (t) {
        TapAction.EXPAND -> R.string.island_tap_expand
        TapAction.OPEN_APP -> R.string.island_tap_open
        TapAction.PLAY_PAUSE -> R.string.island_tap_play
    },
)

@Composable
private fun horizontalPosText(x: Float): String = when {
    abs(x) < 0.005f -> stringResource(R.string.island_center)
    x < 0 -> stringResource(R.string.island_left_pct, (-x * 100f).roundToInt())
    else -> stringResource(R.string.island_right_pct, (x * 100f).roundToInt())
}
