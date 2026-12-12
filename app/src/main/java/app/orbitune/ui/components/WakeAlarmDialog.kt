package app.orbitune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.orbitune.data.model.WakeAlarmConfig
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import java.util.Locale

@Composable
fun WakeAlarmDialog(
    initialConfig: WakeAlarmConfig,
    onSave: (WakeAlarmConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    var enabled by remember(initialConfig) { mutableStateOf(initialConfig.enabled) }
    var hour by remember(initialConfig) { mutableIntStateOf(initialConfig.hour.coerceIn(0, 23)) }
    var minute by remember(initialConfig) { mutableIntStateOf(initialConfig.minute.coerceIn(0, 59)) }
    var fadeSec by remember(initialConfig) { mutableIntStateOf(initialConfig.fadeInSec.coerceIn(10, 60)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(28.dp))
                .testTag("wake_alarm_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, tint = colors.accent)
                        }
                        Column {
                            Text(
                                text = s.wakeAlarmTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = s.wakeAlarmDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = s.close, tint = colors.textSecondary)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.wakeAlarmEnabledTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("wake_alarm_enable_switch"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", hour, minute),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (enabled) colors.accent else colors.textSecondary,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.wakeAlarmHourLabel, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { hour = (hour + 23) % 24 }) {
                                        Icon(Icons.Filled.Remove, contentDescription = s.wakeAlarmHourLabel)
                                    }
                                    Text(
                                        text = String.format(Locale.US, "%02d", hour),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                    )
                                    IconButton(onClick = { hour = (hour + 1) % 24 }) {
                                        Icon(Icons.Filled.Add, contentDescription = s.wakeAlarmHourLabel)
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.wakeAlarmMinuteLabel, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { minute = (minute + 55) % 60 }) {
                                        Icon(Icons.Filled.Remove, contentDescription = s.wakeAlarmMinuteLabel)
                                    }
                                    Text(
                                        text = String.format(Locale.US, "%02d", minute),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                    )
                                    IconButton(onClick = { minute = (minute + 5) % 60 }) {
                                        Icon(Icons.Filled.Add, contentDescription = s.wakeAlarmMinuteLabel)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(6 to 0, 6 to 30, 7 to 0, 8 to 0).forEach { (h, m) ->
                                FilterChip(
                                    selected = hour == h && minute == m,
                                    onClick = {
                                        hour = h
                                        minute = m
                                        enabled = true
                                    },
                                    label = { Text(String.format(Locale.US, "%02d:%02d", h, m)) },
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.wakeAlarmFadeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(15, 30, 45, 60).forEach { sec ->
                            FilterChip(
                                selected = fadeSec == sec,
                                onClick = { fadeSec = sec },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onSave(WakeAlarmConfig(enabled = enabled, hour = hour, minute = minute, fadeInSec = fadeSec))
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wake_alarm_save_button"),
                ) {
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
