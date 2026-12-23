package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FloatHubApplication
import com.example.data.apps.InstalledAppInfo
import com.example.data.local.FloatHubPreferences
import com.example.data.local.FloatingAppEntity
import com.example.data.local.WindowSizePreset
import com.example.data.system.DeviceCapabilities
import com.example.overlay.BubbleOverlayService
import com.example.window.LaunchEvent
import com.example.window.WindowSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    HUB("Hub"),
    LIBRARY("Library"),
    WINDOWS("Windows"),
    SETTINGS("Settings"),
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    ADDED("Added"),
    FAVORITES("Favorites"),
    RESIZABLE("Resizable"),
    USER("User Apps"),
}

data class LibraryUiState(
    val isLoading: Boolean = true,
    val apps: List<InstalledAppInfo> = emptyList(),
    val searchQuery: String = "",
    val filter: LibraryFilter = LibraryFilter.ALL,
    val errorMessage: String? = null,
)

class FloatHubViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FloatHubApplication

    val selectedApps: StateFlow<List<FloatingAppEntity>> = app.appsRepository.allApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<FloatHubPreferences> = app.settingsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FloatHubPreferences())

    val sessions: StateFlow<Map<String, WindowSession>> = app.windowSessionManager.sessions

    val lastEvent: StateFlow<LaunchEvent?> = app.windowSessionManager.lastEvent

    val isOverlayRunning: StateFlow<Boolean> = BubbleOverlayService.isRunning

    private val _capabilities = MutableStateFlow(app.capabilityInspector.inspect())
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _libraryState = MutableStateFlow(LibraryUiState())
    val libraryState: StateFlow<LibraryUiState> = _libraryState.asStateFlow()

    private val _pocAppAPackage = MutableStateFlow<String?>(null)
    val pocAppAPackage: StateFlow<String?> = _pocAppAPackage.asStateFlow()

    private val _pocAppBPackage = MutableStateFlow<String?>(null)
    val pocAppBPackage: StateFlow<String?> = _pocAppBPackage.asStateFlow()

    val iconCache = app.iconCache

    val filteredLibraryApps: StateFlow<List<InstalledAppInfo>> = combine(
        _libraryState,
        selectedApps,
    ) { lib, selected ->
        val selectedMap = selected.associateBy { it.packageName }
        val query = lib.searchQuery.trim().lowercase()
        lib.apps.filter { info ->
            val matchesQuery = query.isEmpty() ||
                info.label.lowercase().contains(query) ||
                info.packageName.lowercase().contains(query)
            if (!matchesQuery) return@filter false

            when (lib.filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.ADDED -> info.packageName in selectedMap
                LibraryFilter.FAVORITES -> selectedMap[info.packageName]?.isFavorite == true
                LibraryFilter.RESIZABLE -> info.isResizable
                LibraryFilter.USER -> !info.isSystemApp
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            selectedApps.collect { apps ->
                app.windowSessionManager.syncSelectedApps(apps)
            }
        }
        refreshCapabilitiesAndApps()
    }

    fun refreshCapabilities() {
        val caps = app.capabilityInspector.inspect()
        _capabilities.value = caps
    }

    fun refreshCapabilitiesAndApps() {
        viewModelScope.launch {
            _libraryState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val caps = app.capabilityInspector.inspect()
                _capabilities.value = caps
                val discovered = app.installedAppsRepository.discoverLaunchableApps(caps)
                _libraryState.update {
                    it.copy(isLoading = false, apps = discovered, errorMessage = null)
                }
            } catch (e: Exception) {
                _libraryState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Unable to query installed applications.",
                    )
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _libraryState.update { it.copy(searchQuery = query) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryState.update { it.copy(filter = filter) }
    }

    fun toggleAppSelected(info: InstalledAppInfo) {
        viewModelScope.launch {
            val existing = selectedApps.value.firstOrNull { it.packageName == info.packageName }
            if (existing != null) {
                app.appsRepository.removeApp(info.packageName)
            } else {
                app.appsRepository.addApp(
                    packageName = info.packageName,
                    label = info.label,
                    compatibilityCode = info.compatibilityStatus.name,
                    defaultSlotIndex = selectedApps.value.size,
                )
            }
        }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch {
            app.appsRepository.removeApp(packageName)
        }
    }

    fun toggleFavorite(packageName: String, current: Boolean) {
        viewModelScope.launch {
            app.appsRepository.setFavorite(packageName, !current)
        }
    }

    fun toggleBubbleEnabled(packageName: String, current: Boolean) {
        viewModelScope.launch {
            app.appsRepository.setBubbleEnabled(packageName, !current)
        }
    }

    fun toggleOverlayService(): Boolean {
        refreshCapabilities()
        val caps = _capabilities.value
        return if (isOverlayRunning.value) {
            BubbleOverlayService.stop(app)
            viewModelScope.launch { app.settingsRepository.setOverlayServiceEnabled(false) }
            true
        } else {
            if (!caps.canDrawOverlays) {
                openOverlayPermissionSettings()
                false
            } else {
                val started = BubbleOverlayService.start(app)
                if (started) {
                    viewModelScope.launch { app.settingsRepository.setOverlayServiceEnabled(true) }
                }
                started
            }
        }
    }

    fun launchOrToggleApp(packageName: String, appLabel: String) {
        app.windowSessionManager.toggleBubble(packageName, appLabel)
    }

    fun openOrRestoreApp(
        packageName: String,
        appLabel: String,
        preset: WindowSizePreset? = null,
    ) {
        val current = sessions.value[packageName]
        app.windowSessionManager.openOrRestore(
            packageName = packageName,
            appLabel = appLabel,
            isRestore = (current?.openCount ?: 0) > 0,
            presetOverride = preset,
        )
    }

    fun minimizeApp(packageName: String, appLabel: String) {
        app.windowSessionManager.minimizeWindow(packageName, appLabel, returnToHome = false)
    }

    fun resizeApp(packageName: String, appLabel: String, preset: WindowSizePreset) {
        app.windowSessionManager.resizeAndRelaunch(packageName, appLabel, preset)
    }

    fun closeControlStrip(packageName: String) {
        app.windowSessionManager.closeControlStrip(packageName)
    }

    fun clearLastEvent() {
        app.windowSessionManager.clearEvent()
    }

    fun selectPocAppA(packageName: String) {
        _pocAppAPackage.value = packageName
    }

    fun selectPocAppB(packageName: String) {
        _pocAppBPackage.value = packageName
    }

    // Settings updates
    fun setBubbleSizeDp(sizeDp: Int) = viewModelScope.launch {
        app.settingsRepository.setBubbleSizeDp(sizeDp)
    }

    fun setBubbleOpacity(opacity: Float) = viewModelScope.launch {
        app.settingsRepository.setBubbleOpacity(opacity)
    }

    fun setEdgeSnapping(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setEdgeSnapping(enabled)
    }

    fun setDefaultWindowPreset(preset: WindowSizePreset) = viewModelScope.launch {
        app.settingsRepository.setDefaultWindowPreset(preset)
    }

    fun setRememberWindowPositions(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setRememberWindowPositions(enabled)
    }

    fun setShowWindowControlStrip(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setShowWindowControlStrip(enabled)
    }

    fun setMaxActiveBubbles(max: Int) = viewModelScope.launch {
        app.settingsRepository.setMaxActiveBubbles(max)
    }

    // System settings intents
    fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${app.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            app.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(fallback)
        }
    }

    fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            app.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(fallback)
        }
    }

    fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            app.startActivity(intent)
        } catch (_: Exception) {
            openOverlayPermissionSettings()
        }
    }
}
