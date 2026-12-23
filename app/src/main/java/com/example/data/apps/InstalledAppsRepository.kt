package com.example.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.example.data.system.DeviceCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class CompatibilityStatus(val label: String) {
    FREEFORM_READY("Freeform Ready"),
    RESIZABLE_OS_LIMITED("Resizable (OS Limited)"),
    NON_RESIZABLE("Task-Only / Fixed"),
    UNKNOWN("Unchecked"),
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val activityClassName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val targetSdkVersion: Int,
    val isResizable: Boolean,
    val resizeModeLabel: String,
    val compatibilityStatus: CompatibilityStatus,
    val compatibilityNote: String,
)

class InstalledAppsRepository(private val context: Context) {

    suspend fun discoverLaunchableApps(capabilities: DeviceCapabilities): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val seenPackages = HashSet<String>()
            val apps = ArrayList<InstalledAppInfo>()

            for (info in resolved) {
                val activityInfo = info.activityInfo ?: continue
                val pkg = activityInfo.packageName ?: continue
                if (pkg == context.packageName || !seenPackages.add(pkg)) continue

                val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                val appInfo = activityInfo.applicationInfo
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val versionName = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).versionName
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0).versionName
                    }
                } catch (_: Exception) {
                    null
                } ?: "—"

                val (isResizable, modeLabel) = inspectResizeSupport(activityInfo, appInfo.targetSdkVersion)
                val (compat, note) = classifyCompatibility(
                    isResizable = isResizable,
                    forceResizable = capabilities.forceResizableEnabled,
                    osFreeformReady = capabilities.isFreeformLikelyAvailable,
                )

                apps.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        label = label,
                        activityClassName = activityInfo.name ?: "",
                        versionName = versionName,
                        isSystemApp = isSystem,
                        targetSdkVersion = appInfo.targetSdkVersion,
                        isResizable = isResizable,
                        resizeModeLabel = modeLabel,
                        compatibilityStatus = compat,
                        compatibilityNote = note,
                    )
                )
            }

            apps.sortedWith(compareBy<InstalledAppInfo> { it.label.lowercase() })
        }

    private fun inspectResizeSupport(activityInfo: ActivityInfo, targetSdk: Int): Pair<Boolean, String> {
        // Public API inspection via ActivityInfo flags/orientation heuristics + screenLayout
        val isFixedOrientation = when (activityInfo.screenOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_LOCKED,
            -> true
            else -> false
        }

        // Apps targeting API 24+ are resizeable by default unless explicitly locked or restricted
        return if (targetSdk >= Build.VERSION_CODES.N && !isFixedOrientation) {
            true to "Resizeable (API $targetSdk)"
        } else if (targetSdk >= Build.VERSION_CODES.N && isFixedOrientation) {
            true to "Orientation-hinted (API $targetSdk)"
        } else {
            false to "Legacy / Fixed (API $targetSdk)"
        }
    }

    private fun classifyCompatibility(
        isResizable: Boolean,
        forceResizable: Boolean,
        osFreeformReady: Boolean,
    ): Pair<CompatibilityStatus, String> {
        return when {
            osFreeformReady && (isResizable || forceResizable) -> {
                CompatibilityStatus.FREEFORM_READY to
                    "Supports launch bounds hints on this device when OS freeform is enabled."
            }
            isResizable || forceResizable -> {
                CompatibilityStatus.RESIZABLE_OS_LIMITED to
                    "App supports multi-window, but freeform windows are disabled at the OS level. Launches via adjacent/task-preserving mode."
            }
            else -> {
                CompatibilityStatus.NON_RESIZABLE to
                    "Targets legacy SDK or fixed layout. Opens in task-preserving mode unless Force Resizable is enabled in Developer Options."
            }
        }
    }
}
