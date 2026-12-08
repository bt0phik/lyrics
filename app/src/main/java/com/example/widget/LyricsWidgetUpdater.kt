package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AlbumArtPosition
import com.example.domain.model.LyricLine
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.SyncStatus
import com.example.domain.model.WidgetAlignment
import com.example.domain.model.WidgetBlock
import com.example.domain.model.WidgetConfig
import com.example.domain.model.WidgetHighlightStyle
import com.example.domain.model.WidgetTheme
import java.util.Locale
import kotlin.math.roundToInt

object LyricsWidgetUpdater {

    private var currentFlipperSlot = 0

    private data class ResolvedPalette(
        val bgStartColor: Int,
        val bgEndColor: Int,
        val borderColor: Int,
        val titleColor: Int,
        val subtitleColor: Int,
        val prevNextColor: Int,
        val sungWordColor: Int,
        val upcomingWordColor: Int,
        val activeWordTextColor: Int,
        val activeAccentColor: Int,
        val controlsColor: Int
    )

    fun updateAllWidgets(
        context: Context,
        snapshot: PlaybackSnapshot,
        config: WidgetConfig,
        albumBitmap: Bitmap?,
        lineChanged: Boolean,
        forceFullUpdate: Boolean
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, LyricsAppWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val palette = resolvePalette(config, snapshot)
        val lines = snapshot.lyrics?.lines.orEmpty()
        val activeIdx = snapshot.activeLineIndex

        val prevText = when {
            lines.isEmpty() -> ""
            activeIdx > 0 -> lines[activeIdx - 1].text
            else -> "♪ ${snapshot.track?.title ?: "Вступление"} ♪"
        }

        val activeLineObj: LyricLine? = lines.getOrNull(activeIdx)
        val activeCharSeq: CharSequence = when {
            snapshot.isLoadingLyrics -> "Загрузка синхронизированного текста…"
            activeLineObj != null -> buildHighlightedLineSpannable(
                line = activeLineObj,
                activeWordIndex = snapshot.activeWordIndex,
                palette = palette,
                style = config.highlightStyle
            )
            lines.isNotEmpty() -> lines.first().text
            snapshot.track != null -> "Текст не найден — попробуйте другой трек"
            else -> "Откройте LyricPulse для поиска музыки"
        }

        val nextText = when {
            lines.isEmpty() -> "Поиск по API iTunes, Deezer и LRCLIB"
            activeIdx < 0 && lines.size > 1 -> lines[1].text
            activeIdx in 0 until lines.lastIndex -> lines[activeIdx + 1].text
            activeIdx == lines.lastIndex -> "♪ Конец композиции ♪"
            else -> ""
        }

        val progress = if (snapshot.durationMs > 0L) {
            ((snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()) * 1000f)
                .toInt()
                .coerceIn(0, 1000)
        } else {
            0
        }

        if (forceFullUpdate) {
            currentFlipperSlot = 0
            widgetIds.forEach { widgetId ->
                val options = manager.getAppWidgetOptions(widgetId)
                val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceAtLeast(160)
                val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140).coerceAtLeast(90)

                val views = buildFullRemoteViews(
                    context = context,
                    snapshot = snapshot,
                    config = config,
                    palette = palette,
                    albumBitmap = albumBitmap,
                    prevText = prevText,
                    activeCharSeq = activeCharSeq,
                    nextText = nextText,
                    progress = progress,
                    widgetWidthDp = minWidthDp,
                    widgetHeightDp = minHeightDp
                )
                manager.updateAppWidget(widgetId, views)
            }
            return
        }

        val partial = RemoteViews(context.packageName, R.layout.widget_lyrics_live)
        if (config.showProgressBar) {
            partial.setProgressBar(R.id.widget_progress, 1000, progress, false)
            if (config.showTimestamps) {
                partial.setTextViewText(R.id.widget_time_elapsed, formatTimeMs(snapshot.positionMs))
            }
        }

        if (config.showLyricsStage) {
            val lyricsGravity = alignmentToGravity(config.lyricsAlignment)
            if (lineChanged) {
                val nextSlot = 1 - currentFlipperSlot
                val prevSlotId = if (nextSlot == 0) R.id.prev_slot_0 else R.id.prev_slot_1
                val activeSlotId = if (nextSlot == 0) R.id.active_slot_0 else R.id.active_slot_1
                val nextSlotId = if (nextSlot == 0) R.id.next_slot_0 else R.id.next_slot_1

                partial.setTextViewText(prevSlotId, prevText)
                partial.setTextViewText(activeSlotId, activeCharSeq)
                partial.setTextViewText(nextSlotId, nextText)

                partial.setTextColor(prevSlotId, palette.prevNextColor)
                partial.setTextColor(nextSlotId, palette.prevNextColor)
                partial.setTextColor(activeSlotId, palette.upcomingWordColor)
                partial.setInt(prevSlotId, "setGravity", lyricsGravity)
                partial.setInt(activeSlotId, "setGravity", lyricsGravity)
                partial.setInt(nextSlotId, "setGravity", lyricsGravity)
                partial.setTextViewTextSize(activeSlotId, TypedValue.COMPLEX_UNIT_SP, config.fontScale.activeSizeSp)
                partial.setTextViewTextSize(prevSlotId, TypedValue.COMPLEX_UNIT_SP, config.fontScale.secondarySizeSp)
                partial.setTextViewTextSize(nextSlotId, TypedValue.COMPLEX_UNIT_SP, config.fontScale.secondarySizeSp)

                partial.showNext(R.id.prev_line_flipper)
                partial.showNext(R.id.active_line_flipper)
                partial.showNext(R.id.next_line_flipper)

                currentFlipperSlot = nextSlot
            } else {
                val activeSlotId = if (currentFlipperSlot == 0) R.id.active_slot_0 else R.id.active_slot_1
                partial.setTextViewText(activeSlotId, activeCharSeq)
            }
        }

        manager.partiallyUpdateAppWidget(widgetIds, partial)
    }

    private fun buildFullRemoteViews(
        context: Context,
        snapshot: PlaybackSnapshot,
        config: WidgetConfig,
        palette: ResolvedPalette,
        albumBitmap: Bitmap?,
        prevText: String,
        activeCharSeq: CharSequence,
        nextText: String,
        progress: Int,
        widgetWidthDp: Int,
        widgetHeightDp: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_lyrics_live)

        val bgBitmap = renderBackgroundBitmap(
            context = context,
            config = config,
            palette = palette,
            widthDp = widgetWidthDp,
            heightDp = widgetHeightDp
        )
        views.setImageViewBitmap(R.id.widget_bg_canvas, bgBitmap)

        val openAppIntent = PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        views.removeAllViews(R.id.widget_blocks_container)
        val orderedVisibleBlocks = config.blockOrder.filter { config.isBlockVisible(it) }
        val blocksToRender = orderedVisibleBlocks.ifEmpty { listOf(WidgetBlock.LYRICS_STAGE) }

        blocksToRender.forEach { block ->
            val blockViews = when (block) {
                WidgetBlock.TRACK_HEADER -> buildHeaderBlock(context, snapshot, config, palette, albumBitmap, openAppIntent)
                WidgetBlock.LYRICS_STAGE -> buildLyricsBlock(context, config, palette, prevText, activeCharSeq, nextText, openAppIntent)
                WidgetBlock.CONTROLS -> buildControlsBlock(context, snapshot, config, palette)
                WidgetBlock.PROGRESS_BAR -> buildProgressBlock(context, snapshot, config, palette, progress)
            }
            views.addView(R.id.widget_blocks_container, blockViews)
        }

        return views
    }

    private fun buildHeaderBlock(
        context: Context,
        snapshot: PlaybackSnapshot,
        config: WidgetConfig,
        palette: ResolvedPalette,
        albumBitmap: Bitmap?,
        openAppIntent: PendingIntent
    ): RemoteViews {
        val header = RemoteViews(context.packageName, R.layout.widget_block_header)
        val track = snapshot.track

        header.setTextViewText(R.id.widget_track_title, track?.title ?: "LyricPulse")
        header.setTextViewText(
            R.id.widget_track_artist,
            track?.artist ?: "Живой текст музыки в реальном времени"
        )
        header.setTextColor(R.id.widget_track_title, palette.titleColor)
        header.setTextColor(R.id.widget_track_artist, palette.subtitleColor)

        if (config.showSyncBadge) {
            val badgeText = when (snapshot.lyrics?.status) {
                SyncStatus.SYNCED_WORD_LEVEL -> "ELRC"
                SyncStatus.SYNCED_LINE_LEVEL -> "SYNC"
                SyncStatus.PLAIN_AUTO_TIMED -> "AUTO"
                else -> "API"
            }
            header.setViewVisibility(R.id.widget_sync_badge, View.VISIBLE)
            header.setTextViewText(R.id.widget_sync_badge, badgeText)
            header.setTextColor(R.id.widget_sync_badge, palette.activeAccentColor)
        } else {
            header.setViewVisibility(R.id.widget_sync_badge, View.GONE)
        }

        when (config.albumArtPosition) {
            AlbumArtPosition.LEFT -> {
                header.setViewVisibility(R.id.widget_album_art_left, View.VISIBLE)
                header.setViewVisibility(R.id.widget_album_art_right, View.GONE)
                bindAlbumArt(header, R.id.widget_album_art_left, albumBitmap)
            }
            AlbumArtPosition.RIGHT -> {
                header.setViewVisibility(R.id.widget_album_art_left, View.GONE)
                header.setViewVisibility(R.id.widget_album_art_right, View.VISIBLE)
                bindAlbumArt(header, R.id.widget_album_art_right, albumBitmap)
            }
            AlbumArtPosition.HIDDEN -> {
                header.setViewVisibility(R.id.widget_album_art_left, View.GONE)
                header.setViewVisibility(R.id.widget_album_art_right, View.GONE)
            }
        }

        header.setOnClickPendingIntent(R.id.widget_header, openAppIntent)
        return header
    }

    private fun bindAlbumArt(views: RemoteViews, imageViewId: Int, albumBitmap: Bitmap?) {
        if (albumBitmap != null) {
            views.setImageViewBitmap(imageViewId, albumBitmap)
        } else {
            views.setImageViewResource(imageViewId, R.drawable.img_default_album_art)
        }
    }

    private fun buildLyricsBlock(
        context: Context,
        config: WidgetConfig,
        palette: ResolvedPalette,
        prevText: String,
        activeCharSeq: CharSequence,
        nextText: String,
        openAppIntent: PendingIntent
    ): RemoteViews {
        val lyrics = RemoteViews(context.packageName, R.layout.widget_block_lyrics)
        val gravity = alignmentToGravity(config.lyricsAlignment)

        lyrics.setInt(R.id.prev_line_flipper, "setDisplayedChild", 0)
        lyrics.setInt(R.id.active_line_flipper, "setDisplayedChild", 0)
        lyrics.setInt(R.id.next_line_flipper, "setDisplayedChild", 0)

        val contextVisibility = if (config.showContextLines) View.VISIBLE else View.GONE
        lyrics.setViewVisibility(R.id.prev_line_flipper, contextVisibility)
        lyrics.setViewVisibility(R.id.next_line_flipper, contextVisibility)

        listOf(R.id.prev_slot_0, R.id.prev_slot_1).forEach { id ->
            lyrics.setTextViewText(id, prevText)
            lyrics.setTextColor(id, palette.prevNextColor)
            lyrics.setInt(id, "setGravity", gravity)
            lyrics.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, config.fontScale.secondarySizeSp)
        }

        listOf(R.id.active_slot_0, R.id.active_slot_1).forEach { id ->
            lyrics.setTextViewText(id, activeCharSeq)
            lyrics.setTextColor(id, palette.upcomingWordColor)
            lyrics.setInt(id, "setGravity", gravity)
            lyrics.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, config.fontScale.activeSizeSp)
        }

        listOf(R.id.next_slot_0, R.id.next_slot_1).forEach { id ->
            lyrics.setTextViewText(id, nextText)
            lyrics.setTextColor(id, palette.prevNextColor)
            lyrics.setInt(id, "setGravity", gravity)
            lyrics.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, config.fontScale.secondarySizeSp)
        }

        lyrics.setOnClickPendingIntent(R.id.widget_lyrics_stage, openAppIntent)
        return lyrics
    }

    private fun buildControlsBlock(
        context: Context,
        snapshot: PlaybackSnapshot,
        config: WidgetConfig,
        palette: ResolvedPalette
    ): RemoteViews {
        val controls = RemoteViews(context.packageName, R.layout.widget_block_controls)
        controls.setInt(R.id.widget_controls_row, "setGravity", alignmentToGravity(config.controlsAlignment))

        controls.setImageViewResource(
            R.id.widget_btn_play_pause,
            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        controls.setInt(R.id.widget_btn_prev, "setColorFilter", palette.controlsColor)
        controls.setInt(R.id.widget_btn_play_pause, "setColorFilter", palette.activeAccentColor)
        controls.setInt(R.id.widget_btn_next, "setColorFilter", palette.controlsColor)

        controls.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            actionPendingIntent(context, LyricsAppWidgetProvider.ACTION_PLAY_PAUSE, 201)
        )
        controls.setOnClickPendingIntent(
            R.id.widget_btn_prev,
            actionPendingIntent(context, LyricsAppWidgetProvider.ACTION_PREV_LINE, 202)
        )
        controls.setOnClickPendingIntent(
            R.id.widget_btn_next,
            actionPendingIntent(context, LyricsAppWidgetProvider.ACTION_NEXT_LINE, 203)
        )

        return controls
    }

    private fun buildProgressBlock(
        context: Context,
        snapshot: PlaybackSnapshot,
        config: WidgetConfig,
        palette: ResolvedPalette,
        progress: Int
    ): RemoteViews {
        val pb = RemoteViews(context.packageName, R.layout.widget_block_progress)
        pb.setProgressBar(R.id.widget_progress, 1000, progress, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pb.setColorStateList(
                R.id.widget_progress,
                "setProgressTintList",
                ColorStateList.valueOf(palette.activeAccentColor)
            )
            pb.setColorStateList(
                R.id.widget_progress,
                "setProgressBackgroundTintList",
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(palette.titleColor, 48))
            )
        }

        if (config.showTimestamps) {
            pb.setViewVisibility(R.id.widget_timestamps_row, View.VISIBLE)
            pb.setTextViewText(R.id.widget_time_elapsed, formatTimeMs(snapshot.positionMs))
            pb.setTextViewText(R.id.widget_time_total, formatTimeMs(snapshot.durationMs))
            pb.setTextColor(R.id.widget_time_elapsed, palette.subtitleColor)
            pb.setTextColor(R.id.widget_time_total, palette.subtitleColor)
        } else {
            pb.setViewVisibility(R.id.widget_timestamps_row, View.GONE)
        }

        return pb
    }

    private fun renderBackgroundBitmap(
        context: Context,
        config: WidgetConfig,
        palette: ResolvedPalette,
        widthDp: Int,
        heightDp: Int
    ): Bitmap {
        val ratio = widthDp.toFloat() / heightDp.toFloat().coerceAtLeast(1f)
        val bmpW: Int
        val bmpH: Int
        if (ratio >= 1f) {
            bmpW = 360
            bmpH = (360f / ratio).roundToInt().coerceIn(120, 360)
        } else {
            bmpH = 360
            bmpW = (360f * ratio).roundToInt().coerceIn(120, 360)
        }

        val scaleFactor = bmpW.toFloat() / widthDp.toFloat().coerceAtLeast(1f)
        val radiusPx = config.cornerRadiusDp * scaleFactor
        val strokePx = (1.5f * scaleFactor).roundToInt().coerceAtLeast(1)

        val alphaInt = (config.bgOpacity.coerceIn(0.15f, 1f) * 255f).roundToInt()
        val startCol = ColorUtils.setAlphaComponent(palette.bgStartColor, alphaInt)
        val endCol = ColorUtils.setAlphaComponent(
            if (config.useGradient) palette.bgEndColor else palette.bgStartColor,
            alphaInt
        )

        val drawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(startCol, endCol)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            if (config.showBorder) {
                setStroke(strokePx, ColorUtils.setAlphaComponent(palette.borderColor, 96))
            }
        }

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, bmpW, bmpH)
        drawable.draw(canvas)
        return bitmap
    }

    private fun alignmentToGravity(alignment: WidgetAlignment): Int = when (alignment) {
        WidgetAlignment.START -> Gravity.START or Gravity.CENTER_VERTICAL
        WidgetAlignment.CENTER -> Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
        WidgetAlignment.END -> Gravity.END or Gravity.CENTER_VERTICAL
    }

    private fun actionPendingIntent(context: Context, actionName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LyricsAppWidgetProvider::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildHighlightedLineSpannable(
        line: LyricLine,
        activeWordIndex: Int,
        palette: ResolvedPalette,
        style: WidgetHighlightStyle
    ): CharSequence {
        val text = line.text
        if (text.isEmpty() || line.words.isEmpty() || activeWordIndex < 0) {
            return text
        }

        val builder = SpannableStringBuilder(text)
        line.words.forEachIndexed { idx, token ->
            val start = token.startCharIndex.coerceIn(0, text.length)
            val end = token.endCharIndex.coerceIn(start, text.length)
            if (start >= end) return@forEachIndexed

            when {
                idx < activeWordIndex -> {
                    builder.setSpan(
                        ForegroundColorSpan(palette.sungWordColor),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }

                idx == activeWordIndex -> {
                    when (style) {
                        WidgetHighlightStyle.GLOW_PILL -> {
                            builder.setSpan(
                                BackgroundColorSpan(palette.activeAccentColor),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                ForegroundColorSpan(palette.activeWordTextColor),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                StyleSpan(Typeface.BOLD),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                RelativeSizeSpan(1.08f),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }

                        WidgetHighlightStyle.BRIGHT_TEXT -> {
                            builder.setSpan(
                                ForegroundColorSpan(palette.activeAccentColor),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                StyleSpan(Typeface.BOLD),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                RelativeSizeSpan(1.13f),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }

                        WidgetHighlightStyle.UNDERLINE_PULSE -> {
                            builder.setSpan(
                                ForegroundColorSpan(palette.activeAccentColor),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                UnderlineSpan(),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                StyleSpan(Typeface.BOLD),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            builder.setSpan(
                                RelativeSizeSpan(1.07f),
                                start,
                                end,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                    }
                }

                else -> {
                    builder.setSpan(
                        ForegroundColorSpan(palette.upcomingWordColor),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }
        return builder
    }

    private fun resolvePalette(config: WidgetConfig, snapshot: PlaybackSnapshot): ResolvedPalette {
        val isAlbumDynamic = config.theme == WidgetTheme.ALBUM_DYNAMIC
        val bgStart = if (isAlbumDynamic) snapshot.dominantBgColor else config.bgColorArgb
        val bgEnd = if (isAlbumDynamic) {
            ColorUtils.blendARGB(snapshot.dominantBgColor, Color.BLACK, 0.35f)
        } else {
            config.bgSecondaryColorArgb
        }
        val accent = if (isAlbumDynamic) snapshot.dominantAccentColor else config.accentColorArgb
        val border = if (isAlbumDynamic) accent else config.borderColorArgb
        val pillText = if (isAlbumDynamic) {
            if (ColorUtils.calculateLuminance(accent) > 0.5) 0xFF0A0B14.toInt() else Color.WHITE
        } else {
            config.activeWordTextColorArgb
        }

        val lyricsBase = config.lyricsTextColorArgb
        val sung = ColorUtils.setAlphaComponent(lyricsBase, 238)
        val upcoming = ColorUtils.setAlphaComponent(lyricsBase, 118)

        return ResolvedPalette(
            bgStartColor = bgStart,
            bgEndColor = bgEnd,
            borderColor = border,
            titleColor = config.titleColorArgb,
            subtitleColor = config.secondaryTextColorArgb,
            prevNextColor = config.secondaryTextColorArgb,
            sungWordColor = sung,
            upcomingWordColor = upcoming,
            activeWordTextColor = pillText,
            activeAccentColor = accent,
            controlsColor = config.controlsColorArgb
        )
    }

    private fun formatTimeMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
    }
}
