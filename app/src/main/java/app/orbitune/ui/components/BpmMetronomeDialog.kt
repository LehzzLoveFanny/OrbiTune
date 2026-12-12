package app.orbitune.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.theme.LocalOrbiTuneColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

object BpmMetronomeHelper {
    fun computeTapBpm(timestampsMs: List<Long>): Int? {
        if (timestampsMs.size < 2) return null
        val recent = timestampsMs.takeLast(8)
        val intervals = ArrayList<Long>(recent.size - 1)
        for (i in 1 until recent.size) {
            val delta = recent[i] - recent[i - 1]
            if (delta in 220L..2500L) {
                intervals.add(delta)
            }
        }
        if (intervals.isEmpty()) return null
        val avgMs = intervals.average()
        if (avgMs <= 0.0) return null
        return (60_000.0 / avgMs).roundToInt().coerceIn(40, 220)
    }
}

@Composable
fun BpmMetronomeDialog(
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    var bpm by remember { mutableIntStateOf(120) }
    var isRunning by remember { mutableStateOf(false) }
    var soundClickEnabled by remember { mutableStateOf(true) }
    var beatCount by remember { mutableIntStateOf(0) }
    var beatFlash by remember { mutableStateOf(false) }
    var lastTapResetMs by remember { mutableLongStateOf(0L) }
    val tapHistory = remember { mutableStateListOf<Long>() }

    val clickPcm = remember {
        val sampleRate = 22050
        val numSamples = (sampleRate * 0.025f).toInt()
        ShortArray(numSamples) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 140f)
            (sin(2.0 * PI * 980.0 * t) * env * Short.MAX_VALUE * 0.65).toInt().toShort()
        }
    }

    LaunchedEffect(isRunning, bpm, soundClickEnabled) {
        if (!isRunning) {
            beatFlash = false
            return@LaunchedEffect
        }
        val periodMs = (60_000L / bpm.coerceIn(40, 220)).coerceAtLeast(220L)
        while (isRunning) {
            beatCount++
            beatFlash = true
            if (soundClickEnabled) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val bufSize = clickPcm.size * 2
                        val track = AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build(),
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(22050)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build(),
                            )
                            .setBufferSizeInBytes(bufSize)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build()
                        track.write(clickPcm, 0, clickPcm.size)
                        track.play()
                        delay(45L)
                        track.stop()
                        track.release()
                    }
                }
            }
            delay(85L)
            beatFlash = false
            delay((periodMs - 85L).coerceAtLeast(120L))
        }
    }

    DisposableEffect(Unit) {
        onDispose { isRunning = false }
    }

    val pulseScale by animateFloatAsState(
        targetValue = if (beatFlash) 1.12f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "bpm_pulse",
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(28.dp))
                .testTag("bpm_metronome_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.bpmMetronomeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = s.bpmMetronomeDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = s.close, tint = colors.textSecondary)
                    }
                }

                // Live Beat Orb & Tap Pad
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(if (beatFlash) colors.accentSoft else colors.surfaceElevated)
                        .border(2.5.dp, if (beatFlash || isRunning) colors.accent else colors.divider, CircleShape)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastTapResetMs > 2600L) {
                                tapHistory.clear()
                            }
                            lastTapResetMs = now
                            tapHistory.add(now)
                            BpmMetronomeHelper.computeTapBpm(tapHistory)?.let { computed ->
                                bpm = computed
                            }
                        }
                        .testTag("bpm_tap_pad"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$bpm",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.accent,
                        )
                        Text(
                            text = "BPM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                            Text(
                                text = s.bpmTapAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                // Beat indicator 4-dot bar
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (dotIdx in 0 until 4) {
                        val activeDot = isRunning && (beatCount % 4 == dotIdx)
                        Box(
                            modifier = Modifier
                                .size(if (activeDot) 12.dp else 9.dp)
                                .clip(CircleShape)
                                .background(if (activeDot) colors.accent else colors.divider),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(onClick = { bpm = (bpm - 1).coerceAtLeast(40) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "-1 BPM")
                    }
                    Slider(
                        value = bpm.toFloat(),
                        onValueChange = { bpm = it.roundToInt().coerceIn(40, 220) },
                        valueRange = 40f..220f,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { bpm = (bpm + 1).coerceAtMost(220) }) {
                        Icon(Icons.Filled.Add, contentDescription = "+1 BPM")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.bpmSoundClickTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = soundClickEnabled, onCheckedChange = { soundClickEnabled = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            tapHistory.clear()
                            bpm = 120
                            beatCount = 0
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(s.bpmResetAction)
                    }
                    Button(
                        onClick = { isRunning = !isRunning },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("bpm_toggle_run_button"),
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isRunning) s.pause else s.play,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
