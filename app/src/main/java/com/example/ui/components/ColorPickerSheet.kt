package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.util.Locale

enum class WidgetColorTarget(val label: String) {
    BG_PRIMARY("Фон 1"),
    BG_SECONDARY("Фон 2"),
    ACCENT("Акцент слов"),
    ACTIVE_WORD_TEXT("Текст капсулы"),
    LYRICS_TEXT("Текст строк"),
    SECONDARY_TEXT("Второй текст"),
    TITLE("Заголовок"),
    CONTROLS("Кнопки"),
    BORDER("Обводка")
}

private val QuickColorSwatches = listOf(
    0xFF00F5D4.toInt(),
    0xFFFF5E7E.toInt(),
    0xFFFFD166.toInt(),
    0xFF7C5CFF.toInt(),
    0xFF38BDF8.toInt(),
    0xFF34D399.toInt(),
    0xFFF97316.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF0B0F1F.toInt(),
    0xFF1E0E38.toInt(),
    0xFF071318.toInt(),
    0xFF141226.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HsvColorPickerPanel(
    colorArgb: Int,
    onColorChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val hsv = remember(colorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(colorArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }

    LaunchedEffect(colorArgb) {
        val next = FloatArray(3)
        AndroidColor.colorToHSV(colorArgb, next)
        // Preserve hue if color is pure black/white/gray so rainbow slider doesn't snap to 0
        if (next[1] > 0.02f && next[2] > 0.02f) {
            hue = next[0]
        }
        sat = next[1]
        value = next[2]
    }

    fun emitHsv(h: Float, s: Float, v: Float) {
        val out = AndroidColor.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
        onColorChanged(out)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 2D Saturation & Value Pad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newS = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val newV = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        sat = newS
                        value = newV
                        emitHsv(hue, newS, newV)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val newS = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val newV = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        sat = newS
                        value = newV
                        emitHsv(hue, newS, newV)
                    }
                }
                .testTag("hsv_sat_val_pad")
        ) {
            val huePureColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.White, huePureColor)
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black)
                    )
                )
                val cx = sat * size.width
                val cy = (1f - value) * size.height
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 11.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // Hue Spectrum Bar + Hex Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val newH = ((offset.x / size.width.toFloat()) * 360f).coerceIn(0f, 360f)
                            hue = newH
                            emitHsv(newH, sat, value)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val newH = ((change.position.x / size.width.toFloat()) * 360f).coerceIn(0f, 360f)
                            hue = newH
                            emitHsv(newH, sat, value)
                        }
                    }
                    .testTag("hsv_hue_bar")
            ) {
                val hueSpectrum = remember {
                    listOf(
                        Color.Red,
                        Color.Yellow,
                        Color.Green,
                        Color.Cyan,
                        Color.Blue,
                        Color.Magenta,
                        Color.Red
                    )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = Brush.horizontalGradient(hueSpectrum))
                    val hx = (hue / 360f) * size.width
                    drawCircle(
                        color = Color.White,
                        radius = 10.dp.toPx(),
                        center = Offset(hx, size.height / 2f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Color(colorArgb))
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(width = 70.dp, height = 28.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "#%06X", 0xFFFFFF and colorArgb),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Quick Swatches
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickColorSwatches.forEach { swatch ->
                val isSelected = (swatch and 0xFFFFFF) == (colorArgb and 0xFFFFFF)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onColorChanged(swatch) }
                )
            }
        }
    }
}
