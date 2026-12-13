package app.orbitune.ui.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.model.RecapUiState
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.screens.settings.SettingsCategoryRow
import app.orbitune.ui.screens.settings.SettingsGroupCard
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    prefs: OrbiTunePreferences,
    accountState: UserAccountState,
    appLanguage: AppLanguage,
    eqState: EqualizerState,
    sleepTimerState: SleepTimerState,
    recapState: RecapUiState,
    bottomContentPadding: Dp,
    onOpenRecap: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenYouTubeLogin: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAmbientMixer: () -> Unit = {},
    onOpenMusicQuiz: () -> Unit = {},
    onOpenWakeAlarm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val displayName = if (accountState.isLoggedIn) {
        accountState.name.ifBlank { s.ytAccountDefaultName }
    } else {
        s.guestName
    }
    val displayEmail = if (accountState.isLoggedIn) {
        accountState.email.ifBlank { s.ytAccountSyncActive }
    } else {
        s.guestEmail
    }

    val totalMinutes = (recapState.totalListeningMs / 60_000L).toInt().coerceAtLeast(0)
    val recapQuickSummary = if (recapState.totalPlays > 0) {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val timeText = if (h > 0) formatLocalized(s.hoursMinutesFmt, h, m) else "$m ${s.minutesShortLabel}"
        "$timeText • ${formatLocalized(s.playsShortFmt, recapState.totalPlays)}"
    } else {
        s.recapSubtitle
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("account_screen"),
        contentPadding = PaddingValues(top = 12.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = s.accountTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
        }

        // Account Profile Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!accountState.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = accountState.avatarUrl,
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = displayEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (accountState.isLoggedIn) {
                        OutlinedButton(
                            onClick = { scope.launch { prefs.clearYouTubeAccount() } },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_logout_button"),
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.logoutToGuest)
                        }
                    } else {
                        Button(
                            onClick = onOpenYouTubeLogin,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_ytm_login_button"),
                        ) {
                            Text(s.signInYouTubeCookie)
                        }
                    }
                }
            }
        }

        // Recap & Statistics Entry Card
        item {
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.BarChart,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.recapTitle,
                    subtitle = recapQuickSummary,
                    testTag = "account_recap_button",
                    onClick = onOpenRecap,
                )
            }
        }

        // Grouped Menu Navigation (Settings, Equalizer, Ambient Soundscape, Sleep Timer)
        item {
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.Settings,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.settingsTitle,
                    subtitle = "${s.settingsCategoryView} • ${appLanguage.nativeName} • ${s.settingsCategoryBackup}",
                    testTag = "account_settings_button",
                    onClick = onOpenSettings,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Equalizer,
                    iconTint = Color(0xFF34C759),
                    title = s.equalizerTitle,
                    subtitle = if (eqState.enabled) s.eqStatusEnabled else s.eqStatusOff,
                    testTag = "account_equalizer_button",
                    onClick = onOpenEqualizer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Spa,
                    iconTint = Color(0xFF64D2FF),
                    title = s.ambientMixerTitle,
                    subtitle = s.ambientMixerSubtitle,
                    testTag = "account_ambient_mixer_button",
                    onClick = onOpenAmbientMixer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Bedtime,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.sleepTimerTitle,
                    subtitle = if (sleepTimerState.isActive) s.timerActiveShort else null,
                    testTag = "account_sleep_timer_button",
                    onClick = onOpenSleepTimer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Quiz,
                    iconTint = Color(0xFFFF375F),
                    title = s.musicQuizTitle,
                    subtitle = s.musicQuizDesc,
                    testTag = "account_music_quiz_button",
                    onClick = onOpenMusicQuiz,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Alarm,
                    iconTint = Color(0xFFFF9F0A),
                    title = s.wakeAlarmTitle,
                    subtitle = s.wakeAlarmDesc,
                    testTag = "account_wake_alarm_button",
                    onClick = onOpenWakeAlarm,
                )
            }
        }

        // Compact App Info Card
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.appInfoTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = s.appInfoSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        color = colors.accentSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("app_version_badge"),
                    ) {
                        Text(
                            text = "v${app.orbitune.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
