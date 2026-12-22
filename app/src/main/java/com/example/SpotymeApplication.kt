package com.example

import android.app.Application
import com.example.data.local.LocalAudioScanner
import com.example.data.local.db.SpotymeDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.remote.LyricsRepository
import com.example.data.remote.OnlineMusicRepository
import com.example.data.repository.AudioLibraryRepository
import com.example.data.repository.LocalAudioLibraryRepository
import com.example.monetization.BillingManager
import com.example.playback.AudioEffectController

class AppContainer(application: Application) {
    val database: SpotymeDatabase by lazy { SpotymeDatabase.getInstance(application) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(application) }
    val audioScanner: LocalAudioScanner by lazy { LocalAudioScanner(application) }
    val libraryRepository: AudioLibraryRepository by lazy {
        LocalAudioLibraryRepository(audioScanner, database.spotymeDao())
    }
    val onlineMusicRepository: OnlineMusicRepository by lazy { OnlineMusicRepository() }
    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(application, database.spotymeDao())
    }
    val audioEffectController: AudioEffectController by lazy { AudioEffectController() }
    val billingManager: BillingManager by lazy { BillingManager(application) }
}

class SpotymeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
