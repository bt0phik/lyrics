package com.example

import android.app.Application
import com.example.data.prefs.WidgetPrefsRepository
import com.example.data.repository.MusicRepository
import com.example.service.PlaybackController

class LyricPulseApp : Application() {
    lateinit var musicRepository: MusicRepository
        private set
    lateinit var widgetPrefsRepository: WidgetPrefsRepository
        private set
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        musicRepository = MusicRepository()
        widgetPrefsRepository = WidgetPrefsRepository(this)
        playbackController = PlaybackController(
            appContext = this,
            musicRepository = musicRepository,
            widgetPrefsRepository = widgetPrefsRepository
        )
    }
}
