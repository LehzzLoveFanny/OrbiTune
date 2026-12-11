package app.orbitune.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrack
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.maxrave.domain.data.model.radiobuilder.RadioBuilder
import com.maxrave.domain.data.model.radiobuilder.RadioSeed
import com.maxrave.domain.data.model.radiobuilder.RadioSeedKind
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RadioBuilderSheet(
    ytManager: YouTubeClientManager,
    recentVideoIds: List<String>,
    onDismiss: () -> Unit,
    onStartRadioQueue: (List<Track>) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var builder by remember { mutableStateOf<RadioBuilder?>(null) }
    var genres by remember { mutableStateOf<List<RadioSeed>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isStarting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var selectedTokens by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectedChips = remember { mutableStateMapOf<Int, String?>() }

    LaunchedEffect(Unit) {
        isLoading = true
        val rbRes = ytManager.loadRadioBuilder()
        val gRes = ytManager.loadRadioGenres(recentVideoIds.take(4))
        rbRes.onSuccess { rb ->
            builder = rb
            var groupCounter = 0
            rb.sections.forEach { section ->
                section.groups.forEach { group ->
                    selectedChips[groupCounter] = group.initialChipId
                    groupCounter++
                }
            }
        }.onFailure {
            errorText = it.message ?: s.radioFailedLoadError
        }
        genres = gRes
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Radio, contentDescription = null, tint = colors.accent)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = builder?.title ?: s.radioBuilderTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = s.radioBuilderDesc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(16.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        OrbiTuneLogoLoader(size = 54.dp, label = s.radioPreparingSeeds)
                    }
                }
                errorText != null -> {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                else -> {
                    val rb = builder
                    if (rb != null) {
                        Text(
                            text = formatLocalized(s.radioSelectArtistsFmt, selectedTokens.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rb.seeds.take(24).forEach { seed ->
                                val isSelected = seed.token in selectedTokens
                                Column(
                                    modifier = Modifier
                                        .width(86.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedTokens = if (isSelected) {
                                                selectedTokens - seed.token
                                            } else {
                                                selectedTokens + seed.token
                                            }
                                        }
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(66.dp)
                                            .clip(if (seed.kind == RadioSeedKind.ARTIST) CircleShape else RoundedCornerShape(14.dp))
                                            .background(colors.surfaceElevated)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 0.8.dp,
                                                color = if (isSelected) colors.accent else colors.divider,
                                                shape = if (seed.kind == RadioSeedKind.ARTIST) CircleShape else RoundedCornerShape(14.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!seed.thumbnail.isNullOrBlank()) {
                                            AsyncImage(
                                                model = seed.thumbnail,
                                                contentDescription = seed.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize(),
                                            )
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .background(colors.accent.copy(alpha = 0.45f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = colors.background,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = seed.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (genres.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = s.radioGenresFromYourMusic,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                genres.forEach { g ->
                                    val selected = g.token in selectedTokens
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedTokens = if (selected) {
                                                selectedTokens - g.token
                                            } else {
                                                selectedTokens + g.token
                                            }
                                        },
                                        label = { Text(g.title) },
                                    )
                                }
                            }
                        }

                        var groupCounter = 0
                        rb.sections.forEach { section ->
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            section.groups.forEach { group ->
                                val idx = groupCounter++
                                val activeChipId = selectedChips[idx]
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    group.chips.forEach { chip ->
                                        val isPicked = activeChipId == chip.id
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                selectedChips[idx] = if (isPicked && !group.required) null else chip.id
                                            },
                                            label = { Text(chip.label) },
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                if (isStarting) return@Button
                                isStarting = true
                                errorText = null
                                scope.launch {
                                    val seeds = selectedTokens.toList().ifEmpty {
                                        rb.seeds.take(2).map { it.token }
                                    }
                                    val chipList = selectedChips.entries.sortedBy { it.key }.mapNotNull { it.value }
                                    ytManager.startBuiltRadio(seeds, chipList)
                                        .onSuccess { res ->
                                            isStarting = false
                                            val tracks = res.items.map { it.toTrack() }
                                            if (tracks.isNotEmpty()) {
                                                onStartRadioQueue(tracks)
                                                onDismiss()
                                            } else {
                                                errorText = s.radioNoSongsError
                                            }
                                        }
                                        .onFailure {
                                            isStarting = false
                                            errorText = it.message ?: s.radioFailedStartError
                                        }
                                }
                            },
                            enabled = !isStarting,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("radio_builder_start_button"),
                        ) {
                            Text(if (isStarting) s.radioBuilding else (rb.doneLabel ?: s.radioPlayNow))
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}
