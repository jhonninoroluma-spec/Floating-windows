package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class WindowSizePreset(
    val displayName: String,
    val widthFraction: Float,
    val heightFraction: Float,
    val description: String,
) {
    COMPACT("Compact", 0.72f, 0.50f, "Small floating card over active app"),
    BALANCED("Balanced", 0.84f, 0.62f, "Ideal multitasking aspect ratio"),
    WIDE("Wide", 0.94f, 0.72f, "Larger workspace for browsers & media"),
    MAXIMIZED("Max", 1.0f, 1.0f, "Full screen bounds"),
}

data class FloatHubPreferences(
    val bubbleSizeDp: Int = 56,
    val bubbleOpacity: Float = 0.94f,
    val edgeSnapping: Boolean = true,
    val defaultWindowPreset: WindowSizePreset = WindowSizePreset.BALANCED,
    val rememberWindowPositions: Boolean = true,
    val showWindowControlStrip: Boolean = true,
    val maxActiveBubbles: Int = 6,
    val overlayServiceEnabled: Boolean = false,
)

private val Context.floatHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "floathub_settings"
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BUBBLE_SIZE_DP = intPreferencesKey("bubble_size_dp")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val EDGE_SNAPPING = booleanPreferencesKey("edge_snapping")
        val DEFAULT_WINDOW_PRESET = stringPreferencesKey("default_window_preset")
        val REMEMBER_WINDOW_POSITIONS = booleanPreferencesKey("remember_window_positions")
        val SHOW_WINDOW_CONTROL_STRIP = booleanPreferencesKey("show_window_control_strip")
        val MAX_ACTIVE_BUBBLES = intPreferencesKey("max_active_bubbles")
        val OVERLAY_SERVICE_ENABLED = booleanPreferencesKey("overlay_service_enabled")
    }

    val preferences: Flow<FloatHubPreferences> = context.floatHubDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val presetName = prefs[Keys.DEFAULT_WINDOW_PRESET] ?: WindowSizePreset.BALANCED.name
            val preset = WindowSizePreset.entries.firstOrNull { it.name == presetName }
                ?: WindowSizePreset.BALANCED
            FloatHubPreferences(
                bubbleSizeDp = (prefs[Keys.BUBBLE_SIZE_DP] ?: 56).coerceIn(44, 76),
                bubbleOpacity = (prefs[Keys.BUBBLE_OPACITY] ?: 0.94f).coerceIn(0.45f, 1.0f),
                edgeSnapping = prefs[Keys.EDGE_SNAPPING] ?: true,
                defaultWindowPreset = preset,
                rememberWindowPositions = prefs[Keys.REMEMBER_WINDOW_POSITIONS] ?: true,
                showWindowControlStrip = prefs[Keys.SHOW_WINDOW_CONTROL_STRIP] ?: true,
                maxActiveBubbles = (prefs[Keys.MAX_ACTIVE_BUBBLES] ?: 6).coerceIn(1, 10),
                overlayServiceEnabled = prefs[Keys.OVERLAY_SERVICE_ENABLED] ?: false,
            )
        }

    suspend fun setBubbleSizeDp(sizeDp: Int) {
        context.floatHubDataStore.edit { it[Keys.BUBBLE_SIZE_DP] = sizeDp.coerceIn(44, 76) }
    }

    suspend fun setBubbleOpacity(opacity: Float) {
        context.floatHubDataStore.edit { it[Keys.BUBBLE_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setEdgeSnapping(enabled: Boolean) {
        context.floatHubDataStore.edit { it[Keys.EDGE_SNAPPING] = enabled }
    }

    suspend fun setDefaultWindowPreset(preset: WindowSizePreset) {
        context.floatHubDataStore.edit { it[Keys.DEFAULT_WINDOW_PRESET] = preset.name }
    }

    suspend fun setRememberWindowPositions(enabled: Boolean) {
        context.floatHubDataStore.edit { it[Keys.REMEMBER_WINDOW_POSITIONS] = enabled }
    }

    suspend fun setShowWindowControlStrip(enabled: Boolean) {
        context.floatHubDataStore.edit { it[Keys.SHOW_WINDOW_CONTROL_STRIP] = enabled }
    }

    suspend fun setMaxActiveBubbles(max: Int) {
        context.floatHubDataStore.edit { it[Keys.MAX_ACTIVE_BUBBLES] = max.coerceIn(1, 10) }
    }

    suspend fun setOverlayServiceEnabled(enabled: Boolean) {
        context.floatHubDataStore.edit { it[Keys.OVERLAY_SERVICE_ENABLED] = enabled }
    }
}
