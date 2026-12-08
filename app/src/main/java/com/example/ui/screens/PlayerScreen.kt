package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.LyricLine
import com.example.domain.model.PlaybackMode
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.SyncStatus
import com.example.ui.theme.AuroraGold
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.NeonCyan
import java.util.Locale

@Composable
fun PlayerScreen(
    snapshot: PlaybackSnapshot,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekToLine: (Int) -> Unit,
    onStepLine: (Int) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onPickLocalAudio: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWidgetStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dynamicAccent by animateColorAsState(
        targetValue = Color(snapshot.dominantAccentColor),
        animationSpec = tween(500),
        label = "dynamicAccent"
    )
    val dynamicBg by animateColorAsState(
        targetValue = Color(snapshot.dominantBgColor),
        animationSpec = tween(600),
        label = "dynamicBg"
    )

    val listState = rememberLazyListState()
    LaunchedEffect(snapshot.activeLineIndex) {
        if (snapshot.activeLineIndex >= 0) {
            val targetIndex = (snapshot.activeLineIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        dynamicBg.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Header Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(dynamicAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = dynamicAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "LyricPulse",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val syncBadgeText = when (snapshot.lyrics?.status) {
                            SyncStatus.SYNCED_WORD_LEVEL -> "ELRC · По словам"
                            SyncStatus.SYNCED_LINE_LEVEL -> "LRCLIB · Живая синхронизация"
                            SyncStatus.PLAIN_AUTO_TIMED -> "Авто-тайминг текста"
                            SyncStatus.INSTRUMENTAL -> "Инструментал"
                            else -> "Ожидание трека"
                        }
                        Text(
                            text = syncBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = dynamicAccent
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalIconButton(
                        onClick = onPickLocalAudio,
                        modifier = Modifier.testTag("local_audio_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = stringResource(R.string.cd_local_audio)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onOpenWidgetStudio,
                        modifier = Modifier.testTag("shortcut_widget_studio"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = dynamicAccent.copy(alpha = 0.2f),
                            contentColor = dynamicAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = "Настроить виджет"
                        )
                    }
                }
            }

            // Track Info Card
            val track = snapshot.track
            if (track == null) {
                EmptyPlayerHero(
                    onOpenSearch = onOpenSearch,
                    onPickLocalAudio = onPickLocalAudio,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = dynamicAccent.copy(alpha = 0.24f),
                            shape = MaterialTheme.shapes.large
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (track.artworkUrl != null) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = stringResource(R.string.cd_album_art),
                                placeholder = painterResource(R.drawable.img_default_album_art),
                                error = painterResource(R.drawable.img_default_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.img_default_album_art),
                                contentDescription = stringResource(R.string.cd_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = dynamicAccent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = track.sourceApi,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dynamicAccent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                if (snapshot.syncOffsetMs != 0L) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AuroraGold.copy(alpha = 0.16f)
                                    ) {
                                        val sign = if (snapshot.syncOffsetMs > 0) "+" else ""
                                        Text(
                                            text = "Сдвиг ${sign}${snapshot.syncOffsetMs / 1000f}с",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AuroraGold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Mode Switch + Sync Fine-Tuning Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!track.previewUrl.isNullOrBlank()) {
                            ModePillChip(
                                label = "Превью 30с",
                                selected = snapshot.playbackMode == PlaybackMode.PREVIEW_AUDIO,
                                icon = Icons.Rounded.MusicNote,
                                accent = dynamicAccent,
                                onClick = { onSwitchMode(PlaybackMode.PREVIEW_AUDIO) },
                                modifier = Modifier.testTag("mode_preview_chip")
                            )
                        }
                        if (track.localUriString != null) {
                            ModePillChip(
                                label = "Локальный",
                                selected = snapshot.playbackMode == PlaybackMode.LOCAL_AUDIO,
                                icon = Icons.Rounded.AudioFile,
                                accent = dynamicAccent,
                                onClick = { onSwitchMode(PlaybackMode.LOCAL_AUDIO) },
                                modifier = Modifier.testTag("mode_local_chip")
                            )
                        }
                        ModePillChip(
                            label = "Весь текст",
                            selected = snapshot.playbackMode == PlaybackMode.FULL_LYRICS_TIMER,
                            icon = Icons.Rounded.Timer,
                            accent = dynamicAccent,
                            onClick = { onSwitchMode(PlaybackMode.FULL_LYRICS_TIMER) },
                            modifier = Modifier.testTag("mode_timer_chip")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { onAdjustOffset(-500L) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("offset_minus_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = "Сдвинуть текст раньше на 0.5с",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onAdjustOffset(500L) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("offset_plus_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Сдвинуть текст позже на 0.5с",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Error banner if stream fallback happened
                snapshot.errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralPulse,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // Real-Time Moving & Word-Highlighted Lyrics Canvas
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.extraLarge
                        )
                ) {
                    val lines = snapshot.lyrics?.lines.orEmpty()
                    when {
                        snapshot.isLoadingLyrics -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = dynamicAccent)
                                    Text(
                                        text = "Получение LRC-таймингов из LRCLIB API…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        lines.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = "Для этого трека синхронизированный текст не найден в базе API.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = onOpenSearch) {
                                        Text("Найти другой трек")
                                    }
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.startMs}" }) { index, line ->
                                    val isActive = index == snapshot.activeLineIndex
                                    val isPast = snapshot.activeLineIndex > index
                                    KaraokeLineItem(
                                        line = line,
                                        isActive = isActive,
                                        isPast = isPast,
                                        activeWordIndex = if (isActive) snapshot.activeWordIndex else -1,
                                        accentColor = dynamicAccent,
                                        onClick = { onSeekToLine(index) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Playback Control Dock
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        val safeDuration = snapshot.durationMs.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = snapshot.positionMs.coerceIn(0L, snapshot.durationMs).toFloat(),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..safeDuration,
                            colors = SliderDefaults.colors(
                                thumbColor = dynamicAccent,
                                activeTrackColor = dynamicAccent,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playback_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDurationMs(snapshot.positionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                IconButton(
                                    onClick = { onStepLine(-1) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("prev_line_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.cd_prev_line),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(dynamicAccent)
                                        .clickable(onClick = onTogglePlayPause)
                                        .testTag("play_pause_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pause),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { onStepLine(1) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("next_line_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.cd_next_line),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Text(
                                text = formatDurationMs(snapshot.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeLineItem(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    activeWordIndex: Int,
    accentColor: Color,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 0.97f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lineScale"
    )

    val containerBg by animateColorAsState(
        targetValue = if (isActive) accentColor.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(260),
        label = "lineBg"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(containerBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (isActive) 12.dp else 6.dp)
    ) {
        if (isActive && line.words.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                line.words.forEachIndexed { idx, word ->
                    val isWordActive = idx == activeWordIndex
                    val isWordSung = idx < activeWordIndex

                    val wordScale by animateFloatAsState(
                        targetValue = if (isWordActive) 1.09f else 1.0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "wordScale"
                    )
                    val wordBg by animateColorAsState(
                        targetValue = if (isWordActive) accentColor else Color.Transparent,
                        animationSpec = tween(140),
                        label = "wordBg"
                    )
                    val wordColor by animateColorAsState(
                        targetValue = when {
                            isWordActive -> MaterialTheme.colorScheme.onPrimary
                            isWordSung -> MaterialTheme.colorScheme.onBackground
                            else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                        },
                        animationSpec = tween(140),
                        label = "wordColor"
                    )

                    Text(
                        text = word.text,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = if (isWordActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = wordColor,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = wordScale
                                scaleY = wordScale
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(wordBg)
                            .padding(
                                horizontal = if (isWordActive) 7.dp else 2.dp,
                                vertical = 2.dp
                            )
                    )
                }
            }
        } else {
            val lineColor by animateColorAsState(
                targetValue = when {
                    isActive -> accentColor
                    isPast -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.50f)
                    else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.36f)
                },
                animationSpec = tween(250),
                label = "inactiveLineColor"
            )
            Text(
                text = line.text,
                style = if (isActive) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.titleLarge
                },
                color = lineColor
            )
        }
    }
}

@Composable
private fun ModePillChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(
                width = 1.dp,
                color = if (selected) accent else Color.Transparent,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyPlayerHero(
    onOpenSearch: () -> Unit,
    onPickLocalAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_default_album_art),
                contentDescription = stringResource(R.string.cd_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(140.dp)
                    .clip(RoundedCornerShape(28.dp))
            )
            Text(
                text = "Живой текст музыки",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Найдите трек через музыкальные API или выберите аудиофайл — текст синхронизируется с подсветкой слов и отобразится в виджете на главном экране.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenSearch,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Найти музыку")
                }
                Button(
                    onClick = onPickLocalAudio,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("С устройства")
                }
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}
