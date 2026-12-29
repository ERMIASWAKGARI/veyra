package com.example

import android.app.Application
import com.example.data.db.VeyraDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.VeyraRepository
import com.example.data.scanner.MediaScanner
import com.example.playback.PlaybackController

class AppContainer(application: Application) {
    val database: VeyraDatabase = VeyraDatabase.getInstance(application)
    val settingsStore: SettingsDataStore = SettingsDataStore(application)
    val repository: VeyraRepository = VeyraRepository(database.veyraDao(), settingsStore)
    val mediaScanner: MediaScanner = MediaScanner(application, repository)
    val playbackController: PlaybackController = PlaybackController(application, repository)
}

class VeyraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
