package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.local.SpeedDatabase
import com.example.data.monitor.DataAlertNotifier
import com.example.data.monitor.SpeedMonitorRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.speedtest.ActiveSpeedTestEngine

class AppContainer(application: Application) {
    val database: SpeedDatabase = Room.databaseBuilder(
        application,
        SpeedDatabase::class.java,
        "speed_meter.db",
    ).build()

    val preferencesRepository = UserPreferencesRepository(application)

    val speedMonitorRepository = SpeedMonitorRepository(
        context = application,
        dailyUsageDao = database.dailyUsageDao(),
        preferencesRepository = preferencesRepository,
    )

    val activeSpeedTestEngine = ActiveSpeedTestEngine(
        speedTestDao = database.speedTestDao(),
    )

    val appDataUsageRepository = com.example.data.monitor.AppDataUsageRepository(application)
}

class SpeedMeterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DataAlertNotifier.ensureChannels(this)
        container = AppContainer(this)
    }
}
