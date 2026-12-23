package com.example.data.system

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import androidx.core.content.ContextCompat

data class DeviceCapabilities(
    val androidVersion: String,
    val sdkInt: Int,
    val manufacturer: String,
    val model: String,
    val hasFreeformFeature: Boolean,
    val freeformSettingEnabled: Boolean,
    val forceResizableEnabled: Boolean,
    val supportsMultiWindowApi: Boolean,
    val supportsPipFeature: Boolean,
    val canDrawOverlays: Boolean,
    val hasNotificationPermission: Boolean,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val densityDpi: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val isLowRamDevice: Boolean,
    val recommendedMaxActiveBubbles: Int,
) {
    val isFreeformLikelyAvailable: Boolean
        get() = sdkInt >= Build.VERSION_CODES.N && (hasFreeformFeature || freeformSettingEnabled)

    val launchStrategySummary: String
        get() = when {
            isFreeformLikelyAvailable -> "Freeform Bounds + Smart Bubble Toggle"
            sdkInt >= Build.VERSION_CODES.N -> "Adjacent Split / Task-Preserving Fallback"
            else -> "Standard Task-Preserving Launch"
        }

    val honestLimitationSummary: String
        get() = when {
            isFreeformLikelyAvailable ->
                "This device reports freeform window support. Android may still open non-resizeable or OEM-restricted apps full-screen, and third-party apps cannot directly drag or hide another app's OS window frame without privileged shell/system APIs."
            else ->
                "Freeform windowing is currently disabled at the OS level on this device. SYSTEM_ALERT_WINDOW only renders Float Hub's bubbles and control pill—it cannot convert another app into a floating window on its own. Enable 'Enable freeform windows' in Developer Options if supported by your ROM, or use Float Hub's task-preserving instant bubble switcher."
        }
}

class DeviceCapabilityInspector(private val context: Context) {

    fun inspect(): DeviceCapabilities {
        val pm = context.packageManager
        val cr = context.contentResolver

        val hasFreeformFeature = pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val supportsPipFeature = pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

        val freeformSettingEnabled = try {
            Settings.Global.getInt(cr, "enable_freeform_support", 0) == 1
        } catch (_: Exception) {
            false
        }

        val forceResizableEnabled = try {
            Settings.Global.getInt(cr, "force_resizable_activities", 0) == 1
        } catch (_: Exception) {
            false
        }

        val canDrawOverlays = Settings.canDrawOverlays(context)
        val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val (widthPx, heightPx, densityDpi) = readDisplayMetrics()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val isLowRam = am?.isLowRamDevice ?: false
        val recommendedMax = when {
            isLowRam || totalRamMb < 3072L -> 2
            totalRamMb < 5120L -> 4
            totalRamMb < 8192L -> 6
            else -> 8
        }

        return DeviceCapabilities(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            hasFreeformFeature = hasFreeformFeature,
            freeformSettingEnabled = freeformSettingEnabled,
            forceResizableEnabled = forceResizableEnabled,
            supportsMultiWindowApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N,
            supportsPipFeature = supportsPipFeature,
            canDrawOverlays = canDrawOverlays,
            hasNotificationPermission = hasNotificationPermission,
            screenWidthPx = widthPx,
            screenHeightPx = heightPx,
            densityDpi = densityDpi,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            isLowRamDevice = isLowRam,
            recommendedMaxActiveBubbles = recommendedMax,
        )
    }

    private fun readDisplayMetrics(): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.maximumWindowMetrics.bounds
            val dpi = context.resources.configuration.densityDpi
            return Triple(bounds.width(), bounds.height(), dpi)
        }
        val metrics = DisplayMetrics()
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        return if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
            Triple(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        } else {
            val res = context.resources.displayMetrics
            Triple(res.widthPixels, res.heightPixels, res.densityDpi)
        }
    }
}
