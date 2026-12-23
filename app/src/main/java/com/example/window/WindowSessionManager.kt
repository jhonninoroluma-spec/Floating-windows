package com.example.window

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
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
    OPEN_FREEFORM("Freeform Float"),
    OPEN_ADJACENT("Adjacent Open"),
    OPEN_TASK_PRESERVED("Active Task"),
    RESTORED("Restored"),
}

enum class LaunchStrategy(val label: String) {
    FREEFORM_BOUNDS("Freeform Floating"),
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

    /**
     * Tracks which open floating app should display the sleek edge-resize grip handle.
     * Null when minimized or when edge resizing is hidden.
     */
    private val _activeResizePackage = MutableStateFlow<String?>(null)
    val activeResizePackage: StateFlow<String?> = _activeResizePackage.asStateFlow()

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
                    val savedBounds = if (
                        app.hasSavedBounds &&
                        app.windowRight > app.windowLeft &&
                        app.windowBottom > app.windowTop
                    ) {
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
        val activePkg = _activeResizePackage.value
        if (activePkg != null && apps.none { it.packageName == activePkg && it.bubbleEnabled }) {
            _activeResizePackage.value = null
        }
    }

    /**
     * Smart floating toggle WITHOUT leaving the underlying active app (e.g. Chrome):
     * - If MINIMIZED -> launches target app directly with freeform bounds + windowingMode=FREEFORM
     *   bundle hint so Android opens it floating above Chrome whenever OS freeform is enabled.
     * - If OPEN -> toggles session back to MINIMIZED & hides the edge-resize grip without
     *   yanking the user to the home screen or closing their underlying app.
     */
    fun toggleBubble(packageName: String, appLabel: String) {
        val current = _sessions.value[packageName]
        if (current != null && current.isOpen) {
            minimizeWindow(packageName, appLabel)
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
        explicitBounds: Rect? = null,
    ) {
        scope.launch {
            val prefs = settingsRepository.preferences.first()
            val caps = capabilityInspector.inspect()
            val entity = appsRepository.getByPackage(packageName)
            val existing = _sessions.value[packageName]
            val preset = presetOverride ?: existing?.sizePreset ?: prefs.defaultWindowPreset

            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent == null) {
                emitEvent(
                    packageName,
                    appLabel,
                    "Cannot launch $appLabel — no launchable activity found.",
                    isError = true,
                )
                return@launch
            }

            val savedBounds = explicitBounds ?: if (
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
            val wantsFloatingBounds = preset != WindowSizePreset.MAXIMIZED

            // Standard public ActivityOptions launch bounds + official AOSP windowing mode key
            // (honored cleanly by Android when OS freeform is enabled; ignored otherwise).
            if (wantsFloatingBounds) {
                options.setLaunchBounds(savedBounds)
            } else {
                options.setLaunchBounds(null)
            }
            val optionsBundle = options.toBundle()

            when {
                caps.isFreeformLikelyAvailable -> {
                    strategy = LaunchStrategy.FREEFORM_BOUNDS
                    targetState = if (isRestore) {
                        FloatingWindowState.RESTORED
                    } else {
                        FloatingWindowState.OPEN_FREEFORM
                    }
                    if (wantsFloatingBounds) {
                        optionsBundle.putInt(KEY_LAUNCH_WINDOWING_MODE, WINDOWING_MODE_FREEFORM)
                    } else {
                        optionsBundle.putInt(KEY_LAUNCH_WINDOWING_MODE, WINDOWING_MODE_FULLSCREEN)
                    }
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                }
                caps.supportsMultiWindowApi && wantsFloatingBounds -> {
                    strategy = LaunchStrategy.ADJACENT_MULTI_WINDOW
                    targetState = if (isRestore) {
                        FloatingWindowState.RESTORED
                    } else {
                        FloatingWindowState.OPEN_ADJACENT
                    }
                    // Request freeform anyway in case OEM pop-up / hidden freeform toggle honors it
                    optionsBundle.putInt(KEY_LAUNCH_WINDOWING_MODE, WINDOWING_MODE_FREEFORM)
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
                else -> {
                    strategy = LaunchStrategy.TASK_PRESERVING
                    targetState = if (isRestore) {
                        FloatingWindowState.RESTORED
                    } else {
                        FloatingWindowState.OPEN_TASK_PRESERVED
                    }
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
            }

            val launchNote = when (strategy) {
                LaunchStrategy.FREEFORM_BOUNDS ->
                    "Floating over current app with bounds ${savedBounds.width()}×${savedBounds.height()} px."
                LaunchStrategy.ADJACENT_MULTI_WINDOW ->
                    "Freeform hint sent (enable OS Freeform Windows in Developer Options so Chrome stays fully behind)."
                LaunchStrategy.TASK_PRESERVING ->
                    "Opened in task-preserving mode."
            }

            try {
                context.startActivity(launchIntent, optionsBundle)

                if (prefs.rememberWindowPositions && wantsFloatingBounds) {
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
                // Show sleek edge-resize grip when floating overlay controls are enabled
                _activeResizePackage.value = if (prefs.showWindowControlStrip && wantsFloatingBounds) {
                    packageName
                } else {
                    null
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
     * Updates the saved window bounds from dragging the floating Liquid Glass edge-resize handle
     * and re-dispatches the real app with the new freeform bounds.
     */
    fun applyResizedBounds(packageName: String, appLabel: String, newBounds: Rect) {
        scope.launch {
            appsRepository.saveWindowBounds(
                packageName,
                newBounds.left,
                newBounds.top,
                newBounds.right,
                newBounds.bottom,
            )
            _sessions.update { map ->
                val cur = map[packageName] ?: WindowSession(packageName, appLabel)
                map + (
                    packageName to cur.copy(
                        bounds = Rect(newBounds),
                        lastUpdatedAt = System.currentTimeMillis(),
                        lastNote = "Resized floating bounds to ${newBounds.width()}×${newBounds.height()} px.",
                    )
                )
            }
            openOrRestore(
                packageName = packageName,
                appLabel = appLabel,
                isRestore = true,
                explicitBounds = newBounds,
            )
        }
    }

    /**
     * Minimizes session back to bubble state WITHOUT forcing navigation to the Home screen,
     * keeping the user's underlying app (e.g. Chrome) untouched.
     */
    fun minimizeWindow(packageName: String, appLabel: String) {
        _sessions.update { map ->
            val current = map[packageName] ?: WindowSession(packageName, appLabel)
            map + (
                packageName to current.copy(
                    state = FloatingWindowState.MINIMIZED,
                    lastUpdatedAt = System.currentTimeMillis(),
                    lastNote = "Minimized to bubble; task preserved in Recents.",
                )
            )
        }
        if (_activeResizePackage.value == packageName) {
            _activeResizePackage.value = _sessions.value.values.firstOrNull { it.isOpen }?.packageName
        }
        emitEvent(packageName, appLabel, "Minimized $appLabel to bubble.")
    }

    fun hideBubbleSession(packageName: String, appLabel: String) {
        if (_activeResizePackage.value == packageName) {
            _activeResizePackage.value = null
        }
        _sessions.update { map ->
            val current = map[packageName] ?: return@update map
            map + (
                packageName to current.copy(
                    state = FloatingWindowState.MINIMIZED,
                    lastUpdatedAt = System.currentTimeMillis(),
                    lastNote = "Bubble dismissed. Re-enable anytime in Float Hub.",
                )
            )
        }
        emitEvent(packageName, appLabel, "Removed $appLabel bubble.")
    }

    fun resizeAndRelaunch(packageName: String, appLabel: String, preset: WindowSizePreset) {
        openOrRestore(packageName, appLabel, isRestore = true, presetOverride = preset)
    }

    fun dismissResizeHandle(packageName: String) {
        if (_activeResizePackage.value == packageName) {
            _activeResizePackage.value = null
        }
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

    private fun emitEvent(packageName: String, appLabel: String, message: String, isError: Boolean = false) {
        _lastEvent.value = LaunchEvent(
            packageName = packageName,
            appLabel = appLabel,
            message = message,
            isError = isError,
        )
    }

    companion object {
        // Standard AOSP ActivityOptions bundle key and WindowConfiguration mode constants
        private const val KEY_LAUNCH_WINDOWING_MODE = "android.activity.windowingMode"
        private const val WINDOWING_MODE_FULLSCREEN = 1
        private const val WINDOWING_MODE_FREEFORM = 5
    }
}
