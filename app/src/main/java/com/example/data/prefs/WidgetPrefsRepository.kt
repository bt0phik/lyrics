package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlbumArtPosition
import com.example.domain.model.WidgetAlignment
import com.example.domain.model.WidgetBlock
import com.example.domain.model.WidgetConfig
import com.example.domain.model.WidgetFontScale
import com.example.domain.model.WidgetHighlightStyle
import com.example.domain.model.WidgetTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_settings")

class WidgetPrefsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("widget_theme")
        val HIGHLIGHT_STYLE = stringPreferencesKey("widget_highlight_style")
        val FONT_SCALE = stringPreferencesKey("widget_font_scale")
        val BLOCK_ORDER = stringPreferencesKey("widget_block_order")
        val SHOW_TRACK_HEADER = booleanPreferencesKey("widget_show_track_header")
        val SHOW_LYRICS_STAGE = booleanPreferencesKey("widget_show_lyrics_stage")
        val SHOW_CONTROLS = booleanPreferencesKey("widget_show_controls")
        val SHOW_PROGRESS_BAR = booleanPreferencesKey("widget_show_progress_bar")
        val SHOW_ALBUM_ART = booleanPreferencesKey("widget_show_album_art")
        val ALBUM_ART_POSITION = stringPreferencesKey("widget_album_art_position")
        val LYRICS_ALIGNMENT = stringPreferencesKey("widget_lyrics_alignment")
        val CONTROLS_ALIGNMENT = stringPreferencesKey("widget_controls_alignment")
        val SHOW_CONTEXT_LINES = booleanPreferencesKey("widget_show_context_lines")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("widget_show_timestamps")
        val SHOW_SYNC_BADGE = booleanPreferencesKey("widget_show_sync_badge")
        val BG_COLOR = intPreferencesKey("widget_bg_color")
        val BG_SECONDARY_COLOR = intPreferencesKey("widget_bg_secondary_color")
        val USE_GRADIENT = booleanPreferencesKey("widget_use_gradient")
        val BG_OPACITY = floatPreferencesKey("widget_bg_opacity")
        val BORDER_COLOR = intPreferencesKey("widget_border_color")
        val SHOW_BORDER = booleanPreferencesKey("widget_show_border")
        val CORNER_RADIUS = floatPreferencesKey("widget_corner_radius")
        val ACCENT_COLOR = intPreferencesKey("widget_accent_color")
        val ACTIVE_WORD_TEXT_COLOR = intPreferencesKey("widget_active_word_text_color")
        val LYRICS_TEXT_COLOR = intPreferencesKey("widget_lyrics_text_color")
        val SECONDARY_TEXT_COLOR = intPreferencesKey("widget_secondary_text_color")
        val TITLE_COLOR = intPreferencesKey("widget_title_color")
        val CONTROLS_COLOR = intPreferencesKey("widget_controls_color")
    }

    val widgetConfigFlow: Flow<WidgetConfig> = context.widgetDataStore.data.map { prefs ->
        decodeConfig(prefs)
    }

    suspend fun getCurrentConfig(): WidgetConfig = widgetConfigFlow.first()

    suspend fun updateConfig(transform: (WidgetConfig) -> WidgetConfig) {
        context.widgetDataStore.edit { prefs ->
            val current = decodeConfig(prefs)
            val next = transform(current)
            prefs[Keys.THEME] = next.theme.name
            prefs[Keys.HIGHLIGHT_STYLE] = next.highlightStyle.name
            prefs[Keys.FONT_SCALE] = next.fontScale.name
            prefs[Keys.BLOCK_ORDER] = next.blockOrder.joinToString(",") { it.name }
            prefs[Keys.SHOW_TRACK_HEADER] = next.showTrackHeader
            prefs[Keys.SHOW_LYRICS_STAGE] = next.showLyricsStage
            prefs[Keys.SHOW_CONTROLS] = next.showControls
            prefs[Keys.SHOW_PROGRESS_BAR] = next.showProgressBar
            prefs[Keys.SHOW_ALBUM_ART] = next.albumArtPosition != AlbumArtPosition.HIDDEN
            prefs[Keys.ALBUM_ART_POSITION] = next.albumArtPosition.name
            prefs[Keys.LYRICS_ALIGNMENT] = next.lyricsAlignment.name
            prefs[Keys.CONTROLS_ALIGNMENT] = next.controlsAlignment.name
            prefs[Keys.SHOW_CONTEXT_LINES] = next.showContextLines
            prefs[Keys.SHOW_TIMESTAMPS] = next.showTimestamps
            prefs[Keys.SHOW_SYNC_BADGE] = next.showSyncBadge
            prefs[Keys.BG_COLOR] = next.bgColorArgb
            prefs[Keys.BG_SECONDARY_COLOR] = next.bgSecondaryColorArgb
            prefs[Keys.USE_GRADIENT] = next.useGradient
            prefs[Keys.BG_OPACITY] = next.bgOpacity
            prefs[Keys.BORDER_COLOR] = next.borderColorArgb
            prefs[Keys.SHOW_BORDER] = next.showBorder
            prefs[Keys.CORNER_RADIUS] = next.cornerRadiusDp
            prefs[Keys.ACCENT_COLOR] = next.accentColorArgb
            prefs[Keys.ACTIVE_WORD_TEXT_COLOR] = next.activeWordTextColorArgb
            prefs[Keys.LYRICS_TEXT_COLOR] = next.lyricsTextColorArgb
            prefs[Keys.SECONDARY_TEXT_COLOR] = next.secondaryTextColorArgb
            prefs[Keys.TITLE_COLOR] = next.titleColorArgb
            prefs[Keys.CONTROLS_COLOR] = next.controlsColorArgb
        }
    }

    private fun decodeConfig(prefs: Preferences): WidgetConfig {
        val default = WidgetConfig()
        val parsedOrder = prefs[Keys.BLOCK_ORDER]
            ?.split(",")
            ?.mapNotNull { name -> runCatching { WidgetBlock.valueOf(name) }.getOrNull() }
            ?.distinct()
            ?.let { existing ->
                val missing = WidgetBlock.entries.filterNot { it in existing }
                existing + missing
            }
            ?.takeIf { it.size == WidgetBlock.entries.size }
            ?: default.blockOrder

        val artPos = prefs[Keys.ALBUM_ART_POSITION]?.let {
            runCatching { AlbumArtPosition.valueOf(it) }.getOrNull()
        } ?: if (prefs[Keys.SHOW_ALBUM_ART] == false) AlbumArtPosition.HIDDEN else default.albumArtPosition

        return WidgetConfig(
            theme = prefs[Keys.THEME]?.let { runCatching { WidgetTheme.valueOf(it) }.getOrNull() } ?: default.theme,
            highlightStyle = prefs[Keys.HIGHLIGHT_STYLE]?.let { runCatching { WidgetHighlightStyle.valueOf(it) }.getOrNull() } ?: default.highlightStyle,
            fontScale = prefs[Keys.FONT_SCALE]?.let { runCatching { WidgetFontScale.valueOf(it) }.getOrNull() } ?: default.fontScale,
            blockOrder = parsedOrder,
            showTrackHeader = prefs[Keys.SHOW_TRACK_HEADER] ?: default.showTrackHeader,
            showLyricsStage = prefs[Keys.SHOW_LYRICS_STAGE] ?: default.showLyricsStage,
            showControls = prefs[Keys.SHOW_CONTROLS] ?: default.showControls,
            showProgressBar = prefs[Keys.SHOW_PROGRESS_BAR] ?: default.showProgressBar,
            showAlbumArt = artPos != AlbumArtPosition.HIDDEN,
            albumArtPosition = artPos,
            lyricsAlignment = prefs[Keys.LYRICS_ALIGNMENT]?.let { runCatching { WidgetAlignment.valueOf(it) }.getOrNull() } ?: default.lyricsAlignment,
            controlsAlignment = prefs[Keys.CONTROLS_ALIGNMENT]?.let { runCatching { WidgetAlignment.valueOf(it) }.getOrNull() } ?: default.controlsAlignment,
            showContextLines = prefs[Keys.SHOW_CONTEXT_LINES] ?: default.showContextLines,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: default.showTimestamps,
            showSyncBadge = prefs[Keys.SHOW_SYNC_BADGE] ?: default.showSyncBadge,
            bgColorArgb = prefs[Keys.BG_COLOR] ?: default.bgColorArgb,
            bgSecondaryColorArgb = prefs[Keys.BG_SECONDARY_COLOR] ?: default.bgSecondaryColorArgb,
            useGradient = prefs[Keys.USE_GRADIENT] ?: default.useGradient,
            bgOpacity = prefs[Keys.BG_OPACITY] ?: default.bgOpacity,
            borderColorArgb = prefs[Keys.BORDER_COLOR] ?: default.borderColorArgb,
            showBorder = prefs[Keys.SHOW_BORDER] ?: default.showBorder,
            cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: default.cornerRadiusDp,
            accentColorArgb = prefs[Keys.ACCENT_COLOR] ?: default.accentColorArgb,
            activeWordTextColorArgb = prefs[Keys.ACTIVE_WORD_TEXT_COLOR] ?: default.activeWordTextColorArgb,
            lyricsTextColorArgb = prefs[Keys.LYRICS_TEXT_COLOR] ?: default.lyricsTextColorArgb,
            secondaryTextColorArgb = prefs[Keys.SECONDARY_TEXT_COLOR] ?: default.secondaryTextColorArgb,
            titleColorArgb = prefs[Keys.TITLE_COLOR] ?: default.titleColorArgb,
            controlsColorArgb = prefs[Keys.CONTROLS_COLOR] ?: default.controlsColorArgb
        )
    }
}
