package com.horizon.ytmusic

import android.app.Application
import com.horizon.ytmusic.connect.HorizonConnectManager
import com.horizon.ytmusic.data.ArtistLogoRepository
import com.horizon.ytmusic.data.LyricsRepository
import com.horizon.ytmusic.data.PrefsStore
import com.horizon.ytmusic.data.StatsRepository
import com.horizon.ytmusic.media.HorizonEqualizer
import com.horizon.ytmusic.media.PlaybackController

class HorizonApp : Application() {

    lateinit var prefsStore: PrefsStore
        private set
    lateinit var statsRepository: StatsRepository
        private set
    lateinit var playbackController: PlaybackController
        private set
    lateinit var equalizer: HorizonEqualizer
        private set
    lateinit var lyricsRepository: LyricsRepository
        private set
    lateinit var artistLogoRepository: ArtistLogoRepository
        private set
    lateinit var connectManager: HorizonConnectManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefsStore = PrefsStore(this)
        statsRepository = StatsRepository(this)
        playbackController = PlaybackController()
        equalizer = HorizonEqualizer()
        lyricsRepository = LyricsRepository()
        artistLogoRepository = ArtistLogoRepository()
        connectManager = HorizonConnectManager(
            context = this,
            prefsStore = prefsStore,
            playbackController = playbackController,
            statsRepository = statsRepository,
        )
        // HorizonConnectManager is started/stopped in MainActivity onStart/onStop
        // so WifiManager.MulticastLock and UDP/HTTP timers never drain battery in the background.
    }

    companion object {
        lateinit var instance: HorizonApp
            private set
    }
}
