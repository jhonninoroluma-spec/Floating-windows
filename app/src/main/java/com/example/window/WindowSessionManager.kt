package com.example.window

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import com.example.data.local.FloatingAppEntity
import com.example.data.local.FloatingAppsRepository
import com.example.data.local.SettingsRepository
import com.example.data.local.WindowSizePreset
import com.example.data.system.DeviceCapabilityInspector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FloatingWindowState(val displayLabel: String) {
    MINIMIZED("Minimized"),
    OPEN_FREEFORM("Freeform Open"),
    OPEN_ADJACENT("Adjacent Open"),
    OPEN_TASK_PRESERVED("Active Task"),
    RESTORED("Restored"),
}

enum class LaunchStrategy(val label: String) {
    FREEFORM_BOUNDS("Freeform Bounds"),
    ADJACENT_MULTI_WINDOW("Adjacent Split"),
    TASK_PRESERVING("Task-Preserving"),
}

data class WindowSession(
    val packageName: String,
    val appLabel: String,
    val state: FloatingWindowState = FloatingWindowState.MINIMIZED,
    val strategy: LaunchStrategy = LaunchStrategy.TASK_PRESERVING,
    val bounds: Rect? = null,
    val sizePreset: WindowSizePreset = WindowSizePreset.BALANCED,
    val openCount: Int = 0,
    val lastUpdatedAt: Long = System.currentTimeMillis(),
    val lastNote: String = "",
) {
    val isOpen: Boolean
        get() = state == FloatingWindowState.OPEN_FREEFORM ||
            state == FloatingWindowState.OPEN_ADJACENT ||
            state == FloatingWindowState.OPEN_TASK_PRESERVED ||
            state == FloatingWindowState.RESTORED
}

data class LaunchEvent(
    val id: Long = System.nanoTime(),
    val packageName: String,
    val appLabel: String,
    val message: String,
    val isError: Boolean = false,
)

class WindowSessionManager(
    private val context: Context,
    private val appsRepository: FloatingAppsRepository,
    private val settingsRepository: SettingsRepository,
    private val capabilityInspector: DeviceCapabilityInspector,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _sessions = MutableStateFlow<Map<String, WindowSession>>(emptyMap())
    val sessions: StateFlow<Map<String, WindowSession>> = _sessions.asStateFlow()

    private val _activeControlPackage = MutableStateFlow<String?>(null)
    val activeControlPackage: StateFlow<String?> = _activeControlPackage.asStateFlow()

    private val _lastEvent = MutableStateFlow<LaunchEvent?>(null)
    val lastEvent: StateFlow<LaunchEvent?> = _lastEvent.asStateFlow()

    fun syncSelectedApps(apps: List<FloatingAppEntity>) {
        _sessions.update { current ->
            val next = LinkedHashMap<String, WindowSession>()
            for (app in apps) {
                val existing = current[app.packageName]
                if (existing != null) {
                    next[app.packageName] = existing.copy(appLabel = app.appLabel)
                } else {
                    val savedBounds = if (app.hasSavedBounds && app.windowRight > app.windowLeft && app.windowBottom > app.windowTop) {
                        Rect(app.windowLeft, app.windowTop, app.windowRight, app.windowBottom)
                    } else {
                        null
                    }
                    next[app.packageName] = WindowSession(
                        packageName = app.packageName,
                        appLabel = app.appLabel,
                        bounds = savedBounds,
                    )
                }
            }
            next
        }
        val activePkg = _activeControlPackage.value
        if (activePkg != null && apps.none { it.packageName == activePkg }) {
            _activeControlPackage.value = null
        }
    }

    /**
     * Implements the 4-state Smart Floating Toggle:
     * State A (MINIMIZED) -> State B (OPEN)
     * State B/D (OPEN/RESTORED) -> State C (MINIMIZED without killing task)
     * State C (MINIMIZED with openCount > 0) -> State D (RESTORED with saved bounds)
     */
    fun toggleBubble(packageName: String, appLabel: String) {
        val current = _sessions.value[packageName]
        if (current != null && current.isOpen) {
            minimizeWindow(packageName, appLabel, returnToHome = true)
        } else {
            val isRestore = (current?.openCount ?: 0) > 0
            openOrRestore(packageName, appLabel, isRestore = isRestore, presetOverride = null)
        }
    }

    fun openOrRestore(
        packageName: String,
        appLabel: String,
        isRestore: Boolean = false,
        presetOverride: WindowSizePreset? = null,
    ) {
        scope.launch {
            val prefs = settingsRepository.preferences.first()
            val caps = capabilityInspector.inspect()
            val entity = appsRepository.getByPackage(packageName)
            val existing = _sessions.value[packageName]
            val preset = presetOverride ?: existing?.sizePreset ?: prefs.defaultWindowPreset

            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent == null) {
                emitEvent(packageName, appLabel, "Cannot launch $appLabel — no launchable activity found.", isError = true)
                return@launch
            }

            val savedBounds = if (
                presetOverride == null &&
                prefs.rememberWindowPositions &&
                entity != null &&
                entity.hasSavedBounds &&
                entity.windowRight > entity.windowLeft &&
                entity.windowBottom > entity.windowTop
            ) {
                Rect(entity.windowLeft, entity.windowTop, entity.windowRight, entity.windowBottom)
            } else {
                computeBounds(
                    screenWidth = caps.screenWidthPx,
                    screenHeight = caps.screenHeightPx,
                    preset = preset,
                    cascadeIndex = (_sessions.value.values.count { it.isOpen }) % 4,
                )
            }

            val strategy: LaunchStrategy
            val targetState: FloatingWindowState
            val options = ActivityOptions.makeBasic()

            when {
                caps.isFreeformLikelyAvailable -> {
                    strategy = LaunchStrategy.FREEFORM_BOUNDS
                    targetState = if (isRestore) FloatingWindowState.RESTORED else FloatingWindowState.OPEN_FREEFORM
                    if (preset != WindowSizePreset.MAXIMIZED) {
                        options.setLaunchBounds(savedBounds)
                    } else {
                        options.setLaunchBounds(null)
                    }
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                }
                caps.supportsMultiWindowApi && preset != WindowSizePreset.MAXIMIZED -> {
                    strategy = LaunchStrategy.ADJACENT_MULTI_WINDOW
                    targetState = if (isRestore) FloatingWindowState.RESTORED else FloatingWindowState.OPEN_ADJACENT
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
                else -> {
                    strategy = LaunchStrategy.TASK_PRESERVING
                    targetState = if (isRestore) FloatingWindowState.RESTORED else FloatingWindowState.OPEN_TASK_PRESERVED
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
            }

            val launchNote = when (strategy) {
                LaunchStrategy.FREEFORM_BOUNDS ->
                    "Dispatched with freeform bounds ${savedBounds.width()}×${savedBounds.height()} px."
                LaunchStrategy.ADJACENT_MULTI_WINDOW ->
                    "Dispatched with adjacent multi-window flag (OS freeform disabled)."
                LaunchStrategy.TASK_PRESERVING ->
                    "Opened in task-preserving mode; tap bubble to return without closing task."
            }

            try {
                context.startActivity(launchIntent, options.toBundle())

                if (prefs.rememberWindowPositions) {
                    appsRepository.saveWindowBounds(
                        packageName,
                        savedBounds.left,
                        savedBounds.top,
                        savedBounds.right,
                        savedBounds.bottom,
                    )
                }
                appsRepository.markLaunched(packageName)

                val updated = WindowSession(
                    packageName = packageName,
                    appLabel = appLabel,
                    state = targetState,
                    strategy = strategy,
                    bounds = savedBounds,
                    sizePreset = preset,
                    openCount = (existing?.openCount ?: 0) + 1,
                    lastUpdatedAt = System.currentTimeMillis(),
                    lastNote = launchNote,
                )
                _sessions.update { it + (packageName to updated) }
                if (prefs.showWindowControlStrip) {
                    _activeControlPackage.value = packageName
                }
                emitEvent(
                    packageName,
                    appLabel,
                    if (isRestore) "Restored $appLabel (${strategy.label})" else "Opened $appLabel (${strategy.label})",
                )
            } catch (e: Exception) {
                emitEvent(
                    packageName,
                    appLabel,
                    "Launch blocked by system: ${e.message ?: "Unknown restriction"}",
                    isError = true,
                )
            }
        }
    }

    /**
     * Minimizes back to bubble state without terminating the target application's task.
     */
    fun minimizeWindow(packageName: String, appLabel: String, returnToHome: Boolean = false) {
        _sessions.update { map ->
            val current = map[packageName] ?: WindowSession(packageName, appLabel)
            map + (
                packageName to current.copy(
                    state = FloatingWindowState.MINIMIZED,
                    lastUpdatedAt = System.currentTimeMillis(),
                    lastNote = "Minimized to bubble; app task preserved in Recents.",
                )
            )
        }
        if (_activeControlPackage.value == packageName) {
            _activeControlPackage.value = _sessions.value.values.firstOrNull { it.isOpen }?.packageName
        }

        if (returnToHome) {
            try {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(homeIntent)
            } catch (_: Exception) {
                // Ignore if device restricts home navigation from background
            }
        }

        emitEvent(packageName, appLabel, "Minimized $appLabel to bubble (task preserved).")
    }

    fun resizeAndRelaunch(packageName: String, appLabel: String, preset: WindowSizePreset) {
        openOrRestore(packageName, appLabel, isRestore = true, presetOverride = preset)
    }

    fun closeControlStrip(packageName: String) {
        if (_activeControlPackage.value == packageName) {
            _activeControlPackage.value = null
        }
        _sessions.update { map ->
            val current = map[packageName] ?: return@update map
            map + (
                packageName to current.copy(
                    state = FloatingWindowState.MINIMIZED,
                    lastUpdatedAt = System.currentTimeMillis(),
                    lastNote = "Control strip closed; app remains available in Recents.",
                )
            )
        }
        emitEvent(packageName, appLabelOf(packageName), "Closed control bar for ${appLabelOf(packageName)}.")
    }

    fun clearEvent() {
        _lastEvent.value = null
    }

    fun computeBounds(
        screenWidth: Int,
        screenHeight: Int,
        preset: WindowSizePreset,
        cascadeIndex: Int = 0,
    ): Rect {
        if (preset == WindowSizePreset.MAXIMIZED) {
            return Rect(0, 0, screenWidth, screenHeight)
        }
        val w = (screenWidth * preset.widthFraction).toInt().coerceAtLeast(360)
        val h = (screenHeight * preset.heightFraction).toInt().coerceAtLeast(440)
        val offset = cascadeIndex * 28
        val left = (((screenWidth - w) / 2) + offset).coerceIn(16, (screenWidth - w - 16).coerceAtLeast(16))
        val top = (((screenHeight - h) / 2) + offset).coerceIn(96, (screenHeight - h - 96).coerceAtLeast(96))
        return Rect(left, top, (left + w).coerceAtMost(screenWidth), (top + h).coerceAtMost(screenHeight))
    }

    private fun appLabelOf(packageName: String): String =
        _sessions.value[packageName]?.appLabel ?: packageName

    private fun emitEvent(packageName: String, appLabel: String, message: String, isError: Boolean = false) {
        _lastEvent.value = LaunchEvent(
            packageName = packageName,
            appLabel = appLabel,
            message = message,
            isError = isError,
        )
    }
}
