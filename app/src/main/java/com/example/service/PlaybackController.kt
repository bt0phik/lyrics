package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.example.data.prefs.WidgetPrefsRepository
import com.example.data.repository.MusicRepository
import com.example.domain.lyrics.LrcParser
import com.example.domain.model.LyricsDocument
import com.example.domain.model.PlaybackMode
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.TrackItem
import com.example.domain.model.WidgetConfig
import com.example.widget.LyricsWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
    private val appContext: Context,
    private val musicRepository: MusicRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private val _widgetConfig = MutableStateFlow(WidgetConfig())
    val widgetConfig: StateFlow<WidgetConfig> = _widgetConfig.asStateFlow()

    private var currentAlbumBitmap: Bitmap? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isMediaPrepared = false
    private var tickerJob: Job? = null
    private var loadTrackJob: Job? = null

    private var timerAnchorWallMs = 0L
    private var timerAnchorPosMs = 0L

    private var lastWidgetLine = Int.MIN_VALUE
    private var lastWidgetWord = Int.MIN_VALUE
    private var lastProgressPushMs = 0L

    init {
        scope.launch {
            widgetPrefsRepository.widgetConfigFlow.collectLatest { cfg ->
                _widgetConfig.value = cfg
                pushWidgetUpdate(lineChanged = false, forceFull = true)
            }
        }
    }

    fun selectAndPlayTrack(
        track: TrackItem,
        preferredMode: PlaybackMode? = null,
        autoPlay: Boolean = true
    ) {
        loadTrackJob?.cancel()
        stopAudioPlayer()

        val chosenMode = preferredMode ?: when {
            track.localUriString != null -> PlaybackMode.LOCAL_AUDIO
            !track.previewUrl.isNullOrBlank() -> PlaybackMode.PREVIEW_AUDIO
            else -> PlaybackMode.FULL_LYRICS_TIMER
        }

        _state.update {
            it.copy(
                track = track,
                lyrics = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = track.durationMs.coerceAtLeast(30_000L),
                syncOffsetMs = 0L,
                activeLineIndex = -1,
                activeWordIndex = -1,
                playbackMode = chosenMode,
                isLoadingLyrics = true,
                errorMessage = null
            )
        }
        lastWidgetLine = Int.MIN_VALUE
        lastWidgetWord = Int.MIN_VALUE

        loadTrackJob = scope.launch {
            val bitmapDeferred = launch {
                val bmp = musicRepository.loadWidgetAlbumBitmap(track.artworkUrl)
                currentAlbumBitmap = bmp
                val (bg, accent) = musicRepository.extractColorsFromBitmap(bmp)
                _state.update { it.copy(dominantBgColor = bg, dominantAccentColor = accent) }
            }

            val docs = musicRepository.fetchLyricsForTrack(track)
            bitmapDeferred.join()

            val effectiveDuration = when {
                chosenMode == PlaybackMode.PREVIEW_AUDIO -> 30_000L
                docs.lines.isNotEmpty() -> maxOf(track.durationMs, docs.lines.last().endMs)
                else -> track.durationMs.coerceAtLeast(30_000L)
            }

            // For 30s audio previews, jump sync offset to the chorus/mid-song if lyrics start much later
            val smartInitialOffset = if (chosenMode == PlaybackMode.PREVIEW_AUDIO && docs.lines.size > 6) {
                val chorusCandidate = docs.lines[docs.lines.size / 3].startMs
                if (chorusCandidate > 15_000L) chorusCandidate else 0L
            } else {
                0L
            }

            _state.update {
                it.copy(
                    lyrics = docs,
                    durationMs = effectiveDuration,
                    syncOffsetMs = smartInitialOffset,
                    isLoadingLyrics = false
                )
            }

            if (autoPlay) {
                startPlaybackInternal(chosenMode, track)
            } else {
                recalculateActivePositions(forceWidget = true)
            }
        }
    }

    fun switchPlaybackMode(mode: PlaybackMode) {
        val current = _state.value
        val track = current.track ?: return
        if (mode == PlaybackMode.PREVIEW_AUDIO && track.previewUrl.isNullOrBlank()) return
        if (mode == PlaybackMode.LOCAL_AUDIO && track.localUriString.isNullOrBlank()) return

        val wasPlaying = current.isPlaying
        stopAudioPlayer()
        tickerJob?.cancel()

        val nextDuration = when (mode) {
            PlaybackMode.PREVIEW_AUDIO -> 30_000L
            PlaybackMode.LOCAL_AUDIO -> track.durationMs.coerceAtLeast(30_000L)
            PlaybackMode.FULL_LYRICS_TIMER -> {
                val lastEnd = current.lyrics?.lines?.lastOrNull()?.endMs ?: track.durationMs
                maxOf(track.durationMs, lastEnd, 30_000L)
            }
        }

        val nextOffset = if (mode == PlaybackMode.PREVIEW_AUDIO && (current.lyrics?.lines?.size ?: 0) > 6) {
            val lines = current.lyrics!!.lines
            lines[lines.size / 3].startMs
        } else {
            0L
        }

        _state.update {
            it.copy(
                playbackMode = mode,
                positionMs = 0L,
                durationMs = nextDuration,
                syncOffsetMs = nextOffset,
                isPlaying = false
            )
        }

        if (wasPlaying) {
            startPlaybackInternal(mode, track)
        } else {
            recalculateActivePositions(forceWidget = true)
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        val track = current.track ?: return
        if (current.isPlaying) {
            pause()
        } else {
            if ((current.playbackMode == PlaybackMode.PREVIEW_AUDIO || current.playbackMode == PlaybackMode.LOCAL_AUDIO) && mediaPlayer != null && isMediaPrepared) {
                mediaPlayer?.start()
                _state.update { it.copy(isPlaying = true) }
                startTicker()
                ensureForegroundServiceRunning()
                pushWidgetUpdate(lineChanged = false, forceFull = true)
            } else {
                startPlaybackInternal(current.playbackMode, track, resumeFromPos = current.positionMs)
            }
        }
    }

    fun pause() {
        tickerJob?.cancel()
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        _state.update { it.copy(isPlaying = false) }
        pushWidgetUpdate(lineChanged = false, forceFull = true)
        updateServiceNotification()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        timerAnchorPosMs = clamped
        timerAnchorWallMs = SystemClock.elapsedRealtime()
        if (isMediaPrepared) {
            runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
        }
        _state.update { it.copy(positionMs = clamped) }
        recalculateActivePositions(forceWidget = true)
    }

    fun seekToLine(lineIndex: Int) {
        val lines = _state.value.lyrics?.lines ?: return
        val target = lines.getOrNull(lineIndex) ?: return
        val currentOffset = _state.value.syncOffsetMs
        if (_state.value.playbackMode == PlaybackMode.FULL_LYRICS_TIMER) {
            seekTo((target.startMs - currentOffset).coerceAtLeast(0L))
        } else {
            // In audio preview/local mode, adjust sync offset or seek directly
            if (target.startMs <= _state.value.durationMs && currentOffset == 0L) {
                seekTo(target.startMs)
            } else {
                val newOffset = target.startMs - _state.value.positionMs
                _state.update { it.copy(syncOffsetMs = newOffset) }
                recalculateActivePositions(forceWidget = true)
            }
        }
    }

    fun stepLine(delta: Int) {
        val lines = _state.value.lyrics?.lines ?: return
        if (lines.isEmpty()) return
        val currentIdx = _state.value.activeLineIndex.coerceAtLeast(0)
        val nextIdx = (currentIdx + delta).coerceIn(0, lines.lastIndex)
        seekToLine(nextIdx)
    }

    fun adjustSyncOffset(deltaMs: Long) {
        _state.update { it.copy(syncOffsetMs = (it.syncOffsetMs + deltaMs).coerceIn(-180_000L, 240_000L)) }
        recalculateActivePositions(forceWidget = true)
    }

    fun resetSyncOffset() {
        _state.update { it.copy(syncOffsetMs = 0L) }
        recalculateActivePositions(forceWidget = true)
    }

    fun refreshWidgetsNow() {
        pushWidgetUpdate(lineChanged = false, forceFull = true)
    }

    fun getCurrentAlbumBitmap(): Bitmap? = currentAlbumBitmap

    private fun startPlaybackInternal(
        mode: PlaybackMode,
        track: TrackItem,
        resumeFromPos: Long = _state.value.positionMs
    ) {
        when (mode) {
            PlaybackMode.FULL_LYRICS_TIMER -> {
                stopAudioPlayer()
                timerAnchorPosMs = resumeFromPos
                timerAnchorWallMs = SystemClock.elapsedRealtime()
                _state.update { it.copy(isPlaying = true, errorMessage = null) }
                startTicker()
                ensureForegroundServiceRunning()
                pushWidgetUpdate(lineChanged = false, forceFull = true)
            }

            PlaybackMode.PREVIEW_AUDIO -> {
                val url = track.previewUrl
                if (url.isNullOrBlank()) {
                    startPlaybackInternal(PlaybackMode.FULL_LYRICS_TIMER, track, resumeFromPos)
                    return
                }
                prepareAndPlayMedia(url = url, localUri = null, resumePos = resumeFromPos)
            }

            PlaybackMode.LOCAL_AUDIO -> {
                val uriStr = track.localUriString
                if (uriStr.isNullOrBlank()) {
                    startPlaybackInternal(PlaybackMode.FULL_LYRICS_TIMER, track, resumeFromPos)
                    return
                }
                prepareAndPlayMedia(url = null, localUri = Uri.parse(uriStr), resumePos = resumeFromPos)
            }
        }
    }

    private fun prepareAndPlayMedia(url: String?, localUri: Uri?, resumePos: Long) {
        stopAudioPlayer()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (localUri != null) {
                    setDataSource(appContext, localUri)
                } else if (url != null) {
                    setDataSource(url)
                }
                setOnPreparedListener { player ->
                    isMediaPrepared = true
                    val actualDur = player.duration.toLong().takeIf { it > 0L } ?: _state.value.durationMs
                    if (resumePos in 1 until actualDur) {
                        player.seekTo(resumePos.toInt())
                    }
                    player.start()
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            durationMs = actualDur,
                            errorMessage = null
                        )
                    }
                    startTicker()
                    ensureForegroundServiceRunning()
                    pushWidgetUpdate(lineChanged = false, forceFull = true)
                }
                setOnCompletionListener {
                    // Loop or stop cleanly
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                    recalculateActivePositions(forceWidget = true)
                    updateServiceNotification()
                }
                setOnErrorListener { _, _, _ ->
                    isMediaPrepared = false
                    // Graceful fallback to lyric sync timer if stream fails
                    val track = _state.value.track
                    if (track != null) {
                        _state.update {
                            it.copy(
                                playbackMode = PlaybackMode.FULL_LYRICS_TIMER,
                                errorMessage = "Аудиопоток недоступен — запущен таймер синхронизации текста"
                            )
                        }
                        startPlaybackInternal(PlaybackMode.FULL_LYRICS_TIMER, track, 0L)
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Ошибка воспроизведения: ${e.localizedMessage ?: "неизвестная"}"
                )
            }
        }
    }

    private fun stopAudioPlayer() {
        isMediaPrepared = false
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && _state.value.isPlaying) {
                val cur = _state.value
                val newPos = when (cur.playbackMode) {
                    PlaybackMode.FULL_LYRICS_TIMER -> {
                        val elapsed = SystemClock.elapsedRealtime() - timerAnchorWallMs
                        timerAnchorPosMs + elapsed
                    }
                    PlaybackMode.PREVIEW_AUDIO, PlaybackMode.LOCAL_AUDIO -> {
                        if (isMediaPrepared) {
                            runCatching { mediaPlayer?.currentPosition?.toLong() }.getOrNull() ?: cur.positionMs
                        } else {
                            cur.positionMs
                        }
                    }
                }

                if (cur.playbackMode == PlaybackMode.FULL_LYRICS_TIMER && newPos >= cur.durationMs) {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                    recalculateActivePositions(forceWidget = true)
                    updateServiceNotification()
                    break
                }

                _state.update { it.copy(positionMs = newPos) }
                recalculateActivePositions(forceWidget = false)
                delay(110L)
            }
        }
    }

    private fun recalculateActivePositions(forceWidget: Boolean) {
        val snap = _state.value
        val lines = snap.lyrics?.lines.orEmpty()
        val (lineIdx, wordIdx) = LrcParser.findActivePosition(lines, snap.positionMs, snap.syncOffsetMs)

        if (lineIdx != snap.activeLineIndex || wordIdx != snap.activeWordIndex) {
            _state.update { it.copy(activeLineIndex = lineIdx, activeWordIndex = wordIdx) }
        }

        val lineChanged = lineIdx != lastWidgetLine
        val wordChanged = wordIdx != lastWidgetWord
        val now = SystemClock.elapsedRealtime()
        val periodicProgressDue = now - lastProgressPushMs > 1_000L

        if (forceWidget || lineChanged || wordChanged || periodicProgressDue) {
            lastWidgetLine = lineIdx
            lastWidgetWord = wordIdx
            lastProgressPushMs = now
            pushWidgetUpdate(lineChanged = lineChanged, forceFull = forceWidget)
            if (lineChanged || forceWidget) {
                updateServiceNotification()
            }
        }
    }

    private fun pushWidgetUpdate(lineChanged: Boolean, forceFull: Boolean) {
        LyricsWidgetUpdater.updateAllWidgets(
            context = appContext,
            snapshot = _state.value,
            config = _widgetConfig.value,
            albumBitmap = currentAlbumBitmap,
            lineChanged = lineChanged,
            forceFullUpdate = forceFull
        )
    }

    private fun ensureForegroundServiceRunning() {
        val intent = Intent(appContext, LyricsPlaybackService::class.java).apply {
            action = LyricsPlaybackService.ACTION_START_OR_UPDATE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
    }

    private fun updateServiceNotification() {
        val intent = Intent(appContext, LyricsPlaybackService::class.java).apply {
            action = LyricsPlaybackService.ACTION_UPDATE_NOTIFICATION
        }
        runCatching { appContext.startService(intent) }
    }

    fun release() {
        tickerJob?.cancel()
        loadTrackJob?.cancel()
        stopAudioPlayer()
    }
}
