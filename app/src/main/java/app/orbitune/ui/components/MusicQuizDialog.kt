package app.orbitune.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.Track
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage

data class MusicQuizQuestion(
    val prompt: String,
    val subtitle: String?,
    val options: List<Track>,
    val correctTrackId: String,
    val showCoverHint: Boolean,
)

object MusicQuizGenerator {
    fun buildQuestions(
        candidates: List<Track>,
        currentTrack: Track?,
        lyricsState: LyricsState,
    ): List<MusicQuizQuestion> {
        val pool = candidates.distinctBy { it.id }
        if (pool.size < 4) return emptyList()

        val questions = ArrayList<MusicQuizQuestion>()
        if (currentTrack != null &&
            lyricsState.trackId == currentTrack.id &&
            lyricsState.lines.any { !it.isInstrumental && it.text.length >= 16 }
        ) {
            val line = lyricsState.lines
                .filter { !it.isInstrumental && it.text.length >= 16 }
                .shuffled()
                .firstOrNull()
            if (line != null) {
                val distractors = pool.filter { it.id != currentTrack.id }.shuffled().take(3)
                if (distractors.size == 3) {
                    questions.add(
                        MusicQuizQuestion(
                            prompt = "\"${line.text}\"",
                            subtitle = currentTrack.artist,
                            options = (distractors + currentTrack).shuffled(),
                            correctTrackId = currentTrack.id,
                            showCoverHint = false,
                        ),
                    )
                }
            }
        }

        val shuffledTargets = pool.shuffled().take(8)
        shuffledTargets.forEachIndexed { idx, target ->
            val distractors = pool.filter { it.id != target.id }.shuffled().take(3)
            if (distractors.size == 3) {
                val byArtistHint = idx % 2 == 0
                questions.add(
                    MusicQuizQuestion(
                        prompt = if (byArtistHint) target.artist else "${target.title.take(1)}${"•".repeat((target.title.length - 1).coerceIn(3, 10))}",
                        subtitle = if (byArtistHint) target.album else target.artist,
                        options = (distractors + target).shuffled(),
                        correctTrackId = target.id,
                        showCoverHint = true,
                    ),
                )
            }
        }
        return questions
    }
}

@Composable
fun MusicQuizDialog(
    candidateTracks: List<Track>,
    currentTrack: Track?,
    lyricsState: LyricsState,
    onPlayPreviewClip: (Track) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    val questions = remember(candidateTracks.size, currentTrack?.id, lyricsState.lines.size) {
        MusicQuizGenerator.buildQuestions(candidateTracks, currentTrack, lyricsState)
    }

    var questionIdx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var selectedTrackId by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(28.dp))
                .testTag("music_quiz_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, tint = colors.accent)
                        }
                        Column {
                            Text(
                                text = s.musicQuizTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = s.musicQuizDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = s.close, tint = colors.textSecondary)
                    }
                }

                if (questions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceElevated,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = s.musicQuizNotEnoughTracks,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                } else {
                    val q = questions[questionIdx % questions.size]
                    val targetTrack = q.options.first { it.id == q.correctTrackId }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(shape = RoundedCornerShape(999.dp), color = colors.accentSoft) {
                            Text(
                                text = formatLocalized(s.musicQuizScoreFmt, score),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = colors.surfaceElevated) {
                            Text(
                                text = formatLocalized(s.musicQuizStreakFmt, streak),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (q.showCoverHint && targetTrack.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = highResArtworkUrl(targetTrack.thumbnailUrl, size = 240),
                                    contentDescription = targetTrack.artist,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                )
                            }
                            Text(
                                text = q.prompt,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            q.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = { onPlayPreviewClip(targetTrack) },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.musicQuizPlayClip)
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.options.forEach { option ->
                            val isSelected = selectedTrackId == option.id
                            val isCorrect = option.id == q.correctTrackId
                            val answered = selectedTrackId != null
                            val containerColor = when {
                                answered && isCorrect -> Color(0xFF34C759).copy(alpha = 0.22f)
                                answered && isSelected && !isCorrect -> Color(0xFFFF453A).copy(alpha = 0.22f)
                                else -> colors.surfaceElevated
                            }
                            val borderColor = when {
                                answered && isCorrect -> Color(0xFF34C759)
                                answered && isSelected && !isCorrect -> Color(0xFFFF453A)
                                else -> colors.divider
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = containerColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !answered) {
                                        selectedTrackId = option.id
                                        if (option.id == q.correctTrackId) {
                                            score += 10 + streak * 2
                                            streak++
                                        } else {
                                            streak = 0
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = option.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (answered && isCorrect) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF34C759))
                                    }
                                }
                            }
                        }
                    }

                    if (selectedTrackId != null) {
                        Text(
                            text = if (selectedTrackId == q.correctTrackId) s.musicQuizCorrectToast else s.musicQuizWrongToast,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTrackId == q.correctTrackId) Color(0xFF34C759) else Color(0xFFFF453A),
                        )
                        Button(
                            onClick = {
                                selectedTrackId = null
                                questionIdx++
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(s.musicQuizNextQuestion, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
