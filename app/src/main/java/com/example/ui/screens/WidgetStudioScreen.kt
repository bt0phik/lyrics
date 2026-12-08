package com.example.ui.screens

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.domain.model.AlbumArtPosition
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.WidgetAlignment
import com.example.domain.model.WidgetBlock
import com.example.domain.model.WidgetConfig
import com.example.domain.model.WidgetFontScale
import com.example.domain.model.WidgetHighlightStyle
import com.example.domain.model.WidgetTheme
import com.example.ui.components.HsvColorPickerPanel
import com.example.ui.components.LiveWidgetPreviewCard
import com.example.ui.components.WidgetColorTarget
import com.example.ui.theme.AuroraGold
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LightSurfaceHigh
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.widget.LyricsAppWidgetProvider
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class StudioSection(val label: String, val icon: ImageVector) {
    LAYOUT("Блоки и макет", Icons.Rounded.Tune),
    COLORS("Цвета и фон", Icons.Rounded.ColorLens),
    TYPOGRAPHY("Текст и инфо", Icons.Rounded.TextFields)
}

@Composable
fun WidgetStudioScreen(
    snapshot: PlaybackSnapshot,
    config: WidgetConfig,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onMoveBlock: (Int, Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var activeSection by remember { mutableStateOf(StudioSection.LAYOUT) }
    var activeColorTarget by remember { mutableStateOf(WidgetColorTarget.ACCENT) }

    var demoLineIdx by remember { mutableIntStateOf(0) }
    var demoWordIdx by remember { mutableIntStateOf(0) }
    val demoLines = remember {
        listOf(
            "Слова загораются ровно в такт",
            "Текст плавно скользит вверх по строке",
            "Настрой цвет и порядок любых блоков"
        )
    }

    LaunchedEffect(snapshot.isPlaying, snapshot.track?.id) {
        if (!snapshot.isPlaying) {
            while (true) {
                val words = demoLines[demoLineIdx].split(' ')
                for (w in words.indices) {
                    demoWordIdx = w
                    delay(420L)
                }
                demoLineIdx = (demoLineIdx + 1) % demoLines.size
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Studio Header + Live Interactive Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
            ) {
                Image(
                    painter = painterResource(R.drawable.img_widget_hero_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    ObsidianBg.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Конструктор виджета",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Живой предпросмотр изменений",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary.copy(alpha = 0.78f)
                            )
                        }
                    }

                    LiveWidgetPreviewCard(
                        snapshot = snapshot,
                        config = config,
                        demoLines = demoLines,
                        demoLineIdx = demoLineIdx,
                        demoWordIdx = demoWordIdx
                    )
                }
            }

            // One-tap Pin Widget CTA
            Button(
                onClick = {
                    val manager = AppWidgetManager.getInstance(context)
                    val provider = ComponentName(context, LyricsAppWidgetProvider::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
                        val callbackIntent = Intent(context, LyricsAppWidgetProvider::class.java).apply {
                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        }
                        val successCallback = PendingIntent.getBroadcast(
                            context,
                            305,
                            callbackIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val requested = manager.requestPinAppWidget(provider, null, successCallback)
                        if (requested) {
                            onShowMessage("Запрос на добавление виджета отправлен на главный экран")
                        } else {
                            onShowMessage("Добавьте виджет «Живой текст песни» через меню виджетов рабочего стола")
                        }
                    } else {
                        onShowMessage("Удерживайте пустое место на главном экране → Виджеты → LyricPulse")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pin_widget_button")
            ) {
                Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Добавить / закрепить виджет",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Studio Category Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                StudioSection.entries.forEachIndexed { index, section ->
                    SegmentedButton(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = StudioSection.entries.size),
                        icon = {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = section.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.testTag("studio_tab_${section.name}")
                    )
                }
            }

            when (activeSection) {
                StudioSection.LAYOUT -> LayoutAndBlocksSection(
                    config = config,
                    onUpdateConfig = onUpdateConfig,
                    onMoveBlock = onMoveBlock
                )

                StudioSection.COLORS -> ColorsAndBackgroundSection(
                    snapshot = snapshot,
                    config = config,
                    activeColorTarget = activeColorTarget,
                    onSelectColorTarget = { activeColorTarget = it },
                    onUpdateConfig = onUpdateConfig
                )

                StudioSection.TYPOGRAPHY -> TypographyAndInfoSection(
                    config = config,
                    onUpdateConfig = onUpdateConfig,
                    onShowMessage = onShowMessage
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun LayoutAndBlocksSection(
    config: WidgetConfig,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onMoveBlock: (Int, Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rowStepPx = with(LocalDensity.current) { 74.dp.toPx() }
    var draggingBlock by remember { mutableStateOf<WidgetBlock?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Порядок и видимость блоков",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Перетащите блок за ручку или используйте стрелки, чтобы переместить элементы на виджете",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            config.blockOrder.forEachIndexed { index, block ->
                val isDragging = draggingBlock == block
                val visible = config.isBlockVisible(block)
                val visibleCount = config.blockOrder.count { config.isBlockVisible(it) }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDragging) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    tonalElevation = if (isDragging) 8.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .border(
                            width = 1.dp,
                            color = if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(16.dp)
                        )
                        .testTag("reorder_block_${block.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .pointerInput(block, config.blockOrder) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            draggingBlock = block
                                            dragOffsetY = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragEnd = {
                                            draggingBlock = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingBlock = null
                                            dragOffsetY = 0f
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount
                                            val currentIdx = config.blockOrder.indexOf(block)
                                            if (currentIdx >= 0) {
                                                if (dragOffsetY > rowStepPx * 0.6f && currentIdx < config.blockOrder.lastIndex) {
                                                    onMoveBlock(currentIdx, currentIdx + 1)
                                                    dragOffsetY -= rowStepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (dragOffsetY < -rowStepPx * 0.6f && currentIdx > 0) {
                                                    onMoveBlock(currentIdx, currentIdx - 1)
                                                    dragOffsetY += rowStepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "Переместить блок ${block.title}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (visible) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = block.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { if (index > 0) onMoveBlock(index, index - 1) },
                            enabled = index > 0,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("move_up_${block.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Переместить вверх"
                            )
                        }

                        IconButton(
                            onClick = { if (index < config.blockOrder.lastIndex) onMoveBlock(index, index + 1) },
                            enabled = index < config.blockOrder.lastIndex,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("move_down_${block.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Переместить вниз"
                            )
                        }

                        IconButton(
                            onClick = {
                                if (!visible || visibleCount > 1) {
                                    onUpdateConfig { it.withBlockVisible(block, !visible) }
                                }
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("toggle_block_${block.name}")
                        ) {
                            Icon(
                                imageVector = if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (visible) "Скрыть блок" else "Показать блок",
                                tint = if (visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Album Art Position
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Позиция обложки трека", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlbumArtPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = config.albumArtPosition == pos,
                        onClick = {
                            onUpdateConfig {
                                it.copy(
                                    albumArtPosition = pos,
                                    showAlbumArt = pos != AlbumArtPosition.HIDDEN
                                )
                            }
                        },
                        label = { Text(pos.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("art_pos_${pos.name}")
                    )
                }
            }
        }

        // Lyrics Alignment
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Выравнивание текста песни", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetAlignment.entries.forEach { align ->
                    FilterChip(
                        selected = config.lyricsAlignment == align,
                        onClick = { onUpdateConfig { it.copy(lyricsAlignment = align) } },
                        label = { Text(align.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("lyrics_align_${align.name}")
                    )
                }
            }
        }

        // Controls Alignment
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Позиция кнопок управления", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetAlignment.entries.forEach { align ->
                    FilterChip(
                        selected = config.controlsAlignment == align,
                        onClick = { onUpdateConfig { it.copy(controlsAlignment = align) } },
                        label = { Text(align.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("controls_align_${align.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorsAndBackgroundSection(
    snapshot: PlaybackSnapshot,
    config: WidgetConfig,
    activeColorTarget: WidgetColorTarget,
    onSelectColorTarget: (WidgetColorTarget) -> Unit,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Quick Theme Presets
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Быстрые темы", style = MaterialTheme.typography.titleMedium)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(WidgetTheme.entries) { theme ->
                    val selected = config.theme == theme
                    val swatchColors = when (theme) {
                        WidgetTheme.NEON_MIDNIGHT -> listOf(ObsidianBg, NeonCyan)
                        WidgetTheme.AURORA_GLOW -> listOf(ElectricViolet, AuroraGold)
                        WidgetTheme.ALBUM_DYNAMIC -> listOf(
                            Color(snapshot.dominantBgColor),
                            Color(snapshot.dominantAccentColor)
                        )
                        WidgetTheme.CRYSTAL_LIGHT -> listOf(LightSurfaceHigh, ElectricViolet)
                        WidgetTheme.CUSTOM -> listOf(Color(config.bgColorArgb), Color(config.accentColorArgb))
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onUpdateConfig { it.withThemePreset(theme) } }
                            .testTag("theme_card_${theme.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(swatchColors)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (theme == WidgetTheme.CRYSTAL_LIGHT) LightTextPrimary else TextPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Color Target Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Настройка любого цвета", style = MaterialTheme.typography.titleMedium)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WidgetColorTarget.entries) { target ->
                    val targetColor = colorForTarget(config, target)
                    val selected = activeColorTarget == target
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectColorTarget(target) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(targetColor))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        },
                        label = { Text(target.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("color_target_${target.name}")
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                HsvColorPickerPanel(
                    colorArgb = colorForTarget(config, activeColorTarget),
                    onColorChanged = { newColor ->
                        onUpdateConfig { cfg -> applyColorForTarget(cfg, activeColorTarget, newColor) }
                    },
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Opacity, Corner Radius, Gradient & Border
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Непрозрачность фона", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${(config.bgOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.bgOpacity,
                    onValueChange = { op -> onUpdateConfig { it.copy(bgOpacity = op) } },
                    valueRange = 0.15f..1.0f,
                    modifier = Modifier.testTag("slider_bg_opacity")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Скругление углов", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${config.cornerRadiusDp.roundToInt()} dp",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.cornerRadiusDp,
                    onValueChange = { r -> onUpdateConfig { it.copy(cornerRadiusDp = r) } },
                    valueRange = 4f..32f,
                    modifier = Modifier.testTag("slider_corner_radius")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Градиентный фон", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = config.useGradient,
                        onCheckedChange = { use -> onUpdateConfig { it.copy(useGradient = use) } },
                        modifier = Modifier.testTag("toggle_use_gradient")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Контурная обводка", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = config.showBorder,
                        onCheckedChange = { show -> onUpdateConfig { it.copy(showBorder = show) } },
                        modifier = Modifier.testTag("toggle_show_border")
                    )
                }
            }
        }
    }
}

@Composable
private fun TypographyAndInfoSection(
    config: WidgetConfig,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onShowMessage: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Стиль подсветки активного слова", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetHighlightStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.highlightStyle == style,
                        onClick = { onUpdateConfig { it.copy(highlightStyle = style) } },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("highlight_chip_${style.name}")
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Размер шрифта", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WidgetFontScale.entries) { scale ->
                    FilterChip(
                        selected = config.fontScale == scale,
                        onClick = { onUpdateConfig { it.copy(fontScale = scale) } },
                        label = { Text(scale.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("font_chip_${scale.name}")
                    )
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "Детали информации на виджете",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                InfoSwitchRow(
                    label = "Соседние строки (до и после)",
                    checked = config.showContextLines,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showContextLines = v) } },
                    testTag = "toggle_context_lines"
                )
                InfoSwitchRow(
                    label = "Таймкоды под прогрессом",
                    checked = config.showTimestamps,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showTimestamps = v) } },
                    testTag = "toggle_timestamps"
                )
                InfoSwitchRow(
                    label = "Бейдж синхронизации (SYNC / ELRC)",
                    checked = config.showSyncBadge,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showSyncBadge = v) } },
                    testTag = "toggle_sync_badge"
                )
            }
        }

        OutlinedButton(
            onClick = {
                onUpdateConfig { WidgetConfig() }
                onShowMessage("Настройки виджета сброшены к стандартным")
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralPulse),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_widget_config_button")
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Сбросить дизайн виджета")
        }
    }
}

@Composable
private fun InfoSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun colorForTarget(config: WidgetConfig, target: WidgetColorTarget): Int = when (target) {
    WidgetColorTarget.BG_PRIMARY -> config.bgColorArgb
    WidgetColorTarget.BG_SECONDARY -> config.bgSecondaryColorArgb
    WidgetColorTarget.ACCENT -> config.accentColorArgb
    WidgetColorTarget.ACTIVE_WORD_TEXT -> config.activeWordTextColorArgb
    WidgetColorTarget.LYRICS_TEXT -> config.lyricsTextColorArgb
    WidgetColorTarget.SECONDARY_TEXT -> config.secondaryTextColorArgb
    WidgetColorTarget.TITLE -> config.titleColorArgb
    WidgetColorTarget.CONTROLS -> config.controlsColorArgb
    WidgetColorTarget.BORDER -> config.borderColorArgb
}

private fun applyColorForTarget(config: WidgetConfig, target: WidgetColorTarget, color: Int): WidgetConfig {
    val base = config.copy(theme = WidgetTheme.CUSTOM)
    return when (target) {
        WidgetColorTarget.BG_PRIMARY -> base.copy(bgColorArgb = color)
        WidgetColorTarget.BG_SECONDARY -> base.copy(bgSecondaryColorArgb = color)
        WidgetColorTarget.ACCENT -> base.copy(accentColorArgb = color)
        WidgetColorTarget.ACTIVE_WORD_TEXT -> base.copy(activeWordTextColorArgb = color)
        WidgetColorTarget.LYRICS_TEXT -> base.copy(lyricsTextColorArgb = color)
        WidgetColorTarget.SECONDARY_TEXT -> base.copy(secondaryTextColorArgb = color)
        WidgetColorTarget.TITLE -> base.copy(titleColorArgb = color)
        WidgetColorTarget.CONTROLS -> base.copy(controlsColorArgb = color)
        WidgetColorTarget.BORDER -> base.copy(borderColorArgb = color)
    }
}
