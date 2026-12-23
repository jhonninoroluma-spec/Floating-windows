package com.example

import android.app.Application
import com.example.data.apps.AppIconCache
import com.example.data.apps.InstalledAppsRepository
import com.example.data.local.FloatHubDatabase
import com.example.data.local.FloatingAppsRepository
import com.example.data.local.SettingsRepository
import com.example.data.system.DeviceCapabilityInspector
import com.example.window.WindowSessionManager

class FloatHubApplication : Application() {
    lateinit var database: FloatHubDatabase
        private set
    lateinit var appsRepository: FloatingAppsRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var installedAppsRepository: InstalledAppsRepository
        private set
    lateinit var capabilityInspector: DeviceCapabilityInspector
        private set
    lateinit var iconCache: AppIconCache
        private set
    lateinit var windowSessionManager: WindowSessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = FloatHubDatabase.getInstance(this)
        appsRepository = FloatingAppsRepository(database.floatingAppDao())
        settingsRepository = SettingsRepository(this)
        installedAppsRepository = InstalledAppsRepository(this)
        capabilityInspector = DeviceCapabilityInspector(this)
        iconCache = AppIconCache(this)
        windowSessionManager = WindowSessionManager(
            context = this,
            appsRepository = appsRepository,
            settingsRepository = settingsRepository,
            capabilityInspector = capabilityInspector,
        )
    }
}
