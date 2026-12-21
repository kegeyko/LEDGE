package com.ledge.app

import android.app.Application
import com.ledge.app.audio.MusicSyncEngine
import com.ledge.app.ble.BleLedManager
import com.ledge.app.data.LedgePreferences
import com.ledge.app.effects.SoftwareEffectEngine
import com.ledge.app.effects.TimerController
import com.ledge.app.updater.AppUpdater

class LedgeApplication : Application() {
    lateinit var preferences: LedgePreferences
        private set
    lateinit var bleManager: BleLedManager
        private set
    lateinit var musicEngine: MusicSyncEngine
        private set
    lateinit var softwareEffectEngine: SoftwareEffectEngine
        private set
    lateinit var timerController: TimerController
        private set
    lateinit var appUpdater: AppUpdater
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = LedgePreferences(this)
        bleManager = BleLedManager(this, preferences)
        musicEngine = MusicSyncEngine(bleManager, preferences)
        softwareEffectEngine = SoftwareEffectEngine(bleManager)
        timerController = TimerController(bleManager)
        appUpdater = AppUpdater(this, preferences)
    }
}
