package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LyricPulseApp
import com.example.domain.model.PlaybackMode
import com.example.domain.model.PlaybackSnapshot
import com.example.domain.model.TrackItem
import com.example.domain.model.WidgetConfig
import com.example.domain.model.WidgetFontScale
import com.example.domain.model.WidgetHighlightStyle
import com.example.domain.model.WidgetTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val selectedPreset: String = "The Weeknd Blinding Lights",
    val results: List<TrackItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LyricPulseApp
    private val musicRepository = app.musicRepository
    private val widgetPrefs = app.widgetPrefsRepository
    val playbackController = app.playbackController

    val playbackState: StateFlow<PlaybackSnapshot> = playbackController.state
    val widgetConfig: StateFlow<WidgetConfig> = playbackController.widgetConfig

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    val quickSearchPresets = listOf(
        "Поп-хиты" to "The Weeknd Blinding Lights",
        "Синтвейв" to "Daft Punk Instant Crush",
        "Рок-классика" to "Imagine Dragons Believer",
        "Электроника" to "Calvin Harris Summer",
        "Инди" to "Arctic Monkeys Do I Wanna Know"
    )

    init {
        loadInitialTracks()
    }

    private fun loadInitialTracks() {
        viewModelScope.launch {
            _searchState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = musicRepository.searchMusic("The Weeknd Blinding Lights")
            result.onSuccess { tracks ->
                _searchState.update {
                    it.copy(
                        results = tracks,
                        isLoading = false,
                        errorMessage = if (tracks.isEmpty()) "Ничего не найдено по запросу" else null
                    )
                }
                if (playbackState.value.track == null && tracks.isNotEmpty()) {
                    val bestInitial = tracks.firstOrNull { it.hasSyncedLyrics } ?: tracks.first()
                    playbackController.selectAndPlayTrack(
                        track = bestInitial,
                        preferredMode = PlaybackMode.FULL_LYRICS_TIMER,
                        autoPlay = false
                    )
                }
            }.onFailure { err ->
                _searchState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Не удалось подключиться к музыкальному API: ${err.localizedMessage ?: "проверьте сеть"}"
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchState.update { it.copy(query = newQuery) }
    }

    fun executeSearch(queryOverride: String? = null) {
        val targetQuery = (queryOverride ?: _searchState.value.query).trim()
        if (targetQuery.isEmpty()) return

        _searchState.update {
            it.copy(
                query = targetQuery,
                selectedPreset = targetQuery,
                isLoading = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val result = musicRepository.searchMusic(targetQuery)
            result.onSuccess { tracks ->
                _searchState.update {
                    it.copy(
                        results = tracks,
                        isLoading = false,
                        errorMessage = if (tracks.isEmpty()) "Треки не найдены. Попробуйте другой запрос." else null
                    )
                }
            }.onFailure { err ->
                _searchState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Ошибка запроса к API: ${err.localizedMessage ?: "нет сети"}"
                    )
                }
            }
        }
    }

    fun selectTrack(track: TrackItem) {
        playbackController.selectAndPlayTrack(track = track, autoPlay = true)
    }

    fun onLocalAudioPicked(uri: Uri) {
        viewModelScope.launch {
            val localTrack = musicRepository.extractLocalTrackMetadata(app, uri)
            playbackController.selectAndPlayTrack(
                track = localTrack,
                preferredMode = PlaybackMode.LOCAL_AUDIO,
                autoPlay = true
            )
        }
    }

    fun updateWidgetConfig(transform: (WidgetConfig) -> WidgetConfig) {
        viewModelScope.launch {
            widgetPrefs.updateConfig(transform)
        }
    }

    fun moveWidgetBlock(fromIndex: Int, toIndex: Int) {
        updateWidgetConfig { cfg ->
            val mutable = cfg.blockOrder.toMutableList()
            if (fromIndex in mutable.indices && toIndex in mutable.indices && fromIndex != toIndex) {
                val item = mutable.removeAt(fromIndex)
                mutable.add(toIndex, item)
                cfg.copy(blockOrder = mutable)
            } else {
                cfg
            }
        }
    }
}
