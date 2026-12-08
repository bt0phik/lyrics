package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AlbumArtPosition
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.SyncStatus
import com.example.domain.model.WidgetAlignment
import com.example.domain.model.WidgetBlock
import com.example.domain.model.WidgetConfig
import com.example.domain.model.WidgetHighlightStyle
import com.example.domain.model.WidgetTheme
import com.example.ui.screens.formatDurationMs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveWidgetPreviewCard(
    snapshot: PlaybackSnapshot,
    config: WidgetConfig,
    demoLines: List<String>,
    demoLineIdx: Int,
    demoWordIdx: Int,
    modifier: Modifier = Modifier
) {
    val isAlbumDynamic = config.theme == WidgetTheme.ALBUM_DYNAMIC
    val baseStart = if (isAlbumDynamic) Color(snapshot.dominantBgColor) else Color(config.bgColorArgb)
    val baseEnd = if (isAlbumDynamic) {
        Color(snapshot.dominantBgColor).copy(alpha = 0.8f)
    } else if (config.useGradient) {
        Color(config.bgSecondaryColorArgb)
    } else {
        baseStart
    }
    val bgBrush = Brush.linearGradient(
        listOf(
            baseStart.copy(alpha = config.bgOpacity),
            baseEnd.copy(alpha = config.bgOpacity)
        )
    )

    val accentColor = if (isAlbumDynamic) Color(snapshot.dominantAccentColor) else Color(config.accentColorArgb)
    val borderColor = if (isAlbumDynamic) accentColor else Color(config.borderColorArgb)
    val activeWordTextColor = if (isAlbumDynamic) {
        if (accentColor.luminance() > 0.5f) Color.Black else Color.White
    } else {
        Color(config.activeWordTextColorArgb)
    }

    val titleColor = Color(config.titleColorArgb)
    val secondaryColor = Color(config.secondaryTextColorArgb)
    val lyricsBaseColor = Color(config.lyricsTextColorArgb)
    val controlsColor = Color(config.controlsColorArgb)

    val lines = snapshot.lyrics?.lines.orEmpty()
    val hasRealTrack = snapshot.track != null && lines.isNotEmpty()
    val activeIdx = if (hasRealTrack) snapshot.activeLineIndex.coerceAtLeast(0) else demoLineIdx

    val prevLine = when {
        hasRealTrack && activeIdx > 0 -> lines[activeIdx - 1].text
        hasRealTrack -> "♪ ${snapshot.track?.title}"
        else -> demoLines[(demoLineIdx - 1 + demoLines.size) % demoLines.size]
    }
    val activeWords = when {
        hasRealTrack -> lines[activeIdx].words.map { it.text }
        else -> demoLines[demoLineIdx].split(' ')
    }
    val activeWordIdx = if (hasRealTrack && snapshot.isPlaying) {
        snapshot.activeWordIndex
    } else if (hasRealTrack) {
        0
    } else {
        demoWordIdx
    }
    val nextLine = when {
        hasRealTrack && activeIdx + 1 < lines.size -> lines[activeIdx + 1].text
        hasRealTrack -> "♪ Конец композиции"
        else -> demoLines[(demoLineIdx + 1) % demoLines.size]
    }

    val cornerShape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val visibleBlocks = config.blockOrder.filter { config.isBlockVisible(it) }.ifEmpty {
        listOf(WidgetBlock.LYRICS_STAGE)
    }

    Surface(
        shape = cornerShape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (config.showBorder) {
                    Modifier.border(1.2.dp, borderColor.copy(alpha = 0.45f), cornerShape)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleBlocks.forEach { block ->
                when (block) {
                    WidgetBlock.TRACK_HEADER -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (config.albumArtPosition == AlbumArtPosition.LEFT) {
                                PreviewAlbumArt(snapshot.track?.artworkUrl)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = snapshot.track?.title ?: "LyricPulse Studio",
                                        color = titleColor,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (config.showSyncBadge) {
                                        val badge = when (snapshot.lyrics?.status) {
                                            SyncStatus.SYNCED_WORD_LEVEL -> "ELRC"
                                            SyncStatus.SYNCED_LINE_LEVEL -> "SYNC"
                                            else -> "API"
                                        }
                                        Text(
                                            text = badge,
                                            color = accentColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = snapshot.track?.artist ?: "Живой текст на экране",
                                    color = secondaryColor,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (config.albumArtPosition == AlbumArtPosition.RIGHT) {
                                PreviewAlbumArt(snapshot.track?.artworkUrl)
                            }
                        }
                    }

                    WidgetBlock.LYRICS_STAGE -> {
                        val hAlign = when (config.lyricsAlignment) {
                            WidgetAlignment.START -> Alignment.Start
                            WidgetAlignment.CENTER -> Alignment.CenterHorizontally
                            WidgetAlignment.END -> Alignment.End
                        }
                        val textAlign = when (config.lyricsAlignment) {
                            WidgetAlignment.START -> TextAlign.Start
                            WidgetAlignment.CENTER -> TextAlign.Center
                            WidgetAlignment.END -> TextAlign.End
                        }

                        AnimatedContent(
                            targetState = activeIdx,
                            transitionSpec = {
                                (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(260))) togetherWith
                                    (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(200)))
                            },
                            label = "widgetPreviewSlide"
                        ) { _ ->
                            Column(
                                horizontalAlignment = hAlign,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (config.showContextLines) {
                                    Text(
                                        text = prevLine,
                                        color = secondaryColor,
                                        fontSize = config.fontScale.secondarySizeSp.sp,
                                        textAlign = textAlign,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp, hAlign),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Keep unused flowAlign referenced cleanly or use flowAlign
                                    activeWords.forEachIndexed { idx, word ->
                                        val isActiveWord = idx == activeWordIdx
                                        val isSungWord = idx < activeWordIdx

                                        val wordTextColor = when {
                                            isActiveWord && config.highlightStyle == WidgetHighlightStyle.GLOW_PILL -> activeWordTextColor
                                            isActiveWord -> accentColor
                                            isSungWord -> lyricsBaseColor.copy(alpha = 0.94f)
                                            else -> lyricsBaseColor.copy(alpha = 0.46f)
                                        }
                                        val pillColor = if (isActiveWord && config.highlightStyle == WidgetHighlightStyle.GLOW_PILL) {
                                            accentColor
                                        } else {
                                            Color.Transparent
                                        }

                                        Text(
                                            text = word,
                                            color = wordTextColor,
                                            fontSize = config.fontScale.activeSizeSp.sp,
                                            fontWeight = if (isActiveWord) FontWeight.Bold else FontWeight.SemiBold,
                                            textDecoration = if (isActiveWord && config.highlightStyle == WidgetHighlightStyle.UNDERLINE_PULSE) {
                                                TextDecoration.Underline
                                            } else {
                                                TextDecoration.None
                                            },
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(pillColor)
                                                .padding(horizontal = if (pillColor != Color.Transparent) 5.dp else 0.dp)
                                        )
                                    }
                                }

                                if (config.showContextLines) {
                                    Text(
                                        text = nextLine,
                                        color = secondaryColor,
                                        fontSize = config.fontScale.secondarySizeSp.sp,
                                        textAlign = textAlign,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    WidgetBlock.CONTROLS -> {
                        val hArrange = when (config.controlsAlignment) {
                            WidgetAlignment.START -> Arrangement.Start
                            WidgetAlignment.CENTER -> Arrangement.Center
                            WidgetAlignment.END -> Arrangement.End
                        }
                        Row(
                            horizontalArrangement = hArrange,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = null,
                                    tint = controlsColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Icon(
                                    imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = null,
                                    tint = controlsColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    WidgetBlock.PROGRESS_BAR -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val progress = if (snapshot.durationMs > 0L) {
                                (snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.35f
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = accentColor,
                                trackColor = titleColor.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                            if (config.showTimestamps) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = formatDurationMs(snapshot.positionMs),
                                        color = secondaryColor,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = formatDurationMs(snapshot.durationMs.coerceAtLeast(180_000L)),
                                        color = secondaryColor,
                                        fontSize = 10.sp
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

@Composable
private fun PreviewAlbumArt(artworkUrl: String?) {
    if (artworkUrl != null) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = stringResource(R.string.cd_album_art),
            placeholder = painterResource(R.drawable.img_default_album_art),
            error = painterResource(R.drawable.img_default_album_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Image(
            painter = painterResource(R.drawable.img_default_album_art),
            contentDescription = stringResource(R.string.cd_album_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    }
}
