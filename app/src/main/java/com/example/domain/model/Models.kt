package com.example.domain.model

enum class SyncStatus {
    SYNCED_WORD_LEVEL,
    SYNCED_LINE_LEVEL,
    PLAIN_AUTO_TIMED,
    INSTRUMENTAL,
    NONE
}

data class WordToken(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val startCharIndex: Int,
    val endCharIndex: Int
)

data class LyricLine(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<WordToken>
)

data class LyricsDocument(
    val lines: List<LyricLine>,
    val status: SyncStatus,
    val sourceName: String
)

data class TrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val previewUrl: String?,
    val localUriString: String? = null,
    val sourceApi: String,
    val hasSyncedLyrics: Boolean = false
)

enum class PlaybackMode {
    PREVIEW_AUDIO,
    FULL_LYRICS_TIMER,
    LOCAL_AUDIO
}

enum class WidgetTheme(val label: String) {
    NEON_MIDNIGHT("Неон"),
    AURORA_GLOW("Аврора"),
    ALBUM_DYNAMIC("Обложка"),
    CRYSTAL_LIGHT("Кристалл"),
    CUSTOM("Свой")
}

enum class WidgetHighlightStyle(val label: String) {
    GLOW_PILL("Капсула"),
    BRIGHT_TEXT("Свечение"),
    UNDERLINE_PULSE("Линия")
}

enum class WidgetFontScale(val label: String, val activeSizeSp: Float, val secondarySizeSp: Float) {
    COMPACT("Компактный", 15f, 11.5f),
    MEDIUM("Средний", 18f, 13f),
    LARGE("Крупный", 21f, 14.5f),
    HUGE("Огромный", 24f, 16f)
}

enum class WidgetBlock(val title: String, val subtitle: String) {
    TRACK_HEADER("Трек и обложка", "Название, исполнитель и обложка"),
    LYRICS_STAGE("Текст песни", "Анимированные строки и подсветка слов"),
    CONTROLS("Кнопки плеера", "Назад, пауза/плей и вперёд"),
    PROGRESS_BAR("Прогресс", "Полоса воспроизведения и время")
}

enum class WidgetAlignment(val label: String) {
    START("Слева"),
    CENTER("По центру"),
    END("Справа")
}

enum class AlbumArtPosition(val label: String) {
    LEFT("Слева"),
    RIGHT("Справа"),
    HIDDEN("Скрыть")
}

data class WidgetConfig(
    val theme: WidgetTheme = WidgetTheme.NEON_MIDNIGHT,
    val highlightStyle: WidgetHighlightStyle = WidgetHighlightStyle.GLOW_PILL,
    val fontScale: WidgetFontScale = WidgetFontScale.MEDIUM,
    val blockOrder: List<WidgetBlock> = listOf(
        WidgetBlock.TRACK_HEADER,
        WidgetBlock.LYRICS_STAGE,
        WidgetBlock.CONTROLS,
        WidgetBlock.PROGRESS_BAR
    ),
    val showTrackHeader: Boolean = true,
    val showLyricsStage: Boolean = true,
    val showControls: Boolean = true,
    val showProgressBar: Boolean = true,
    val showAlbumArt: Boolean = true,
    val albumArtPosition: AlbumArtPosition = AlbumArtPosition.LEFT,
    val lyricsAlignment: WidgetAlignment = WidgetAlignment.START,
    val controlsAlignment: WidgetAlignment = WidgetAlignment.CENTER,
    val showContextLines: Boolean = true,
    val showTimestamps: Boolean = true,
    val showSyncBadge: Boolean = false,
    val bgColorArgb: Int = 0xFF0B0F1F.toInt(),
    val bgSecondaryColorArgb: Int = 0xFF0A1C28.toInt(),
    val useGradient: Boolean = true,
    val bgOpacity: Float = 0.92f,
    val borderColorArgb: Int = 0xFF00F5D4.toInt(),
    val showBorder: Boolean = true,
    val cornerRadiusDp: Float = 24f,
    val accentColorArgb: Int = 0xFF00F5D4.toInt(),
    val activeWordTextColorArgb: Int = 0xFF071318.toInt(),
    val lyricsTextColorArgb: Int = 0xFFFFFFFF.toInt(),
    val secondaryTextColorArgb: Int = 0x8CFFFFFF.toInt(),
    val titleColorArgb: Int = 0xFFFFFFFF.toInt(),
    val controlsColorArgb: Int = 0xEBFFFFFF.toInt()
) {
    fun isBlockVisible(block: WidgetBlock): Boolean = when (block) {
        WidgetBlock.TRACK_HEADER -> showTrackHeader
        WidgetBlock.LYRICS_STAGE -> showLyricsStage
        WidgetBlock.CONTROLS -> showControls
        WidgetBlock.PROGRESS_BAR -> showProgressBar
    }

    fun withBlockVisible(block: WidgetBlock, visible: Boolean): WidgetConfig = when (block) {
        WidgetBlock.TRACK_HEADER -> copy(showTrackHeader = visible)
        WidgetBlock.LYRICS_STAGE -> copy(showLyricsStage = visible)
        WidgetBlock.CONTROLS -> copy(showControls = visible)
        WidgetBlock.PROGRESS_BAR -> copy(showProgressBar = visible)
    }

    fun withThemePreset(target: WidgetTheme): WidgetConfig = when (target) {
        WidgetTheme.NEON_MIDNIGHT -> copy(
            theme = target,
            bgColorArgb = 0xFF0B0F1F.toInt(),
            bgSecondaryColorArgb = 0xFF0A1C28.toInt(),
            useGradient = true,
            bgOpacity = 0.92f,
            borderColorArgb = 0xFF00F5D4.toInt(),
            showBorder = true,
            accentColorArgb = 0xFF00F5D4.toInt(),
            activeWordTextColorArgb = 0xFF071318.toInt(),
            lyricsTextColorArgb = 0xFFFFFFFF.toInt(),
            secondaryTextColorArgb = 0x8CFFFFFF.toInt(),
            titleColorArgb = 0xFFFFFFFF.toInt(),
            controlsColorArgb = 0xEBFFFFFF.toInt()
        )

        WidgetTheme.AURORA_GLOW -> copy(
            theme = target,
            bgColorArgb = 0xFF1E0E38.toInt(),
            bgSecondaryColorArgb = 0xFF3D1742.toInt(),
            useGradient = true,
            bgOpacity = 0.92f,
            borderColorArgb = 0xFFFFD166.toInt(),
            showBorder = true,
            accentColorArgb = 0xFFFFD166.toInt(),
            activeWordTextColorArgb = 0xFF210E36.toInt(),
            lyricsTextColorArgb = 0xFFFFFFFF.toInt(),
            secondaryTextColorArgb = 0x99EBD5FF.toInt(),
            titleColorArgb = 0xFFFFFFFF.toInt(),
            controlsColorArgb = 0xEBFFFFFF.toInt()
        )

        WidgetTheme.ALBUM_DYNAMIC -> copy(
            theme = target,
            useGradient = true,
            bgOpacity = 0.92f,
            showBorder = true,
            lyricsTextColorArgb = 0xFFFFFFFF.toInt(),
            secondaryTextColorArgb = 0x8CFFFFFF.toInt(),
            titleColorArgb = 0xFFFFFFFF.toInt(),
            controlsColorArgb = 0xEBFFFFFF.toInt()
        )

        WidgetTheme.CRYSTAL_LIGHT -> copy(
            theme = target,
            bgColorArgb = 0xFFF5F6FF.toInt(),
            bgSecondaryColorArgb = 0xFFE3EAFF.toInt(),
            useGradient = true,
            bgOpacity = 0.95f,
            borderColorArgb = 0xFF6C3BF5.toInt(),
            showBorder = true,
            accentColorArgb = 0xFF6C3BF5.toInt(),
            activeWordTextColorArgb = 0xFFFFFFFF.toInt(),
            lyricsTextColorArgb = 0xFF141226.toInt(),
            secondaryTextColorArgb = 0x80141226.toInt(),
            titleColorArgb = 0xFF141226.toInt(),
            controlsColorArgb = 0xD9141226.toInt()
        )

        WidgetTheme.CUSTOM -> copy(theme = WidgetTheme.CUSTOM)
    }
}

data class PlaybackSnapshot(
    val track: TrackItem? = null,
    val lyrics: LyricsDocument? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val syncOffsetMs: Long = 0L,
    val activeLineIndex: Int = -1,
    val activeWordIndex: Int = -1,
    val playbackMode: PlaybackMode = PlaybackMode.FULL_LYRICS_TIMER,
    val isLoadingLyrics: Boolean = false,
    val errorMessage: String? = null,
    val dominantBgColor: Int = 0xFF0E101C.toInt(),
    val dominantAccentColor: Int = 0xFF00F5D4.toInt()
)
