package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.Minimize
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.apps.AppIconCache
import com.example.data.apps.InstalledAppInfo
import com.example.data.local.FloatingAppEntity
import com.example.data.local.WindowSizePreset
import com.example.data.system.DeviceCapabilities
import com.example.ui.components.RealAppIcon
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFloatHubColors
import com.example.window.WindowSession

@Composable
fun WindowsScreen(
    capabilities: DeviceCapabilities,
    selectedApps: List<FloatingAppEntity>,
    discoveredApps: List<InstalledAppInfo>,
    sessions: Map<String, WindowSession>,
    pocAppAPackage: String?,
    pocAppBPackage: String?,
    iconCache: AppIconCache,
    onRefreshCapabilities: () -> Unit,
    onOpenOrRestore: (String, String, WindowSizePreset?) -> Unit,
    onMinimize: (String, String) -> Unit,
    onResizePreset: (String, String, WindowSizePreset) -> Unit,
    onCloseControl: (String) -> Unit,
    onSelectPocA: (String) -> Unit,
    onSelectPocB: (String) -> Unit,
    onGrantOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenDevOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = LocalFloatHubColors.current
    val activeSessions = sessions.values.toList()
        .sortedWith(compareByDescending<WindowSession> { it.isOpen }.thenByDescending { it.lastUpdatedAt })

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Windows & Compatibility",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Real task sessions, OS freeform inspection & permissions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefreshCapabilities,
                    modifier = Modifier.testTag("windows_refresh_caps_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Re-check device capabilities",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Honest Limitation & Capability Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (capabilities.isFreeformLikelyAvailable) {
                            sem.ready.copy(alpha = 0.4f)
                        } else {
                            sem.warning.copy(alpha = 0.4f)
                        },
                        RoundedCornerShape(22.dp),
                    ),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (capabilities.isFreeformLikelyAvailable) {
                        sem.readyContainer.copy(alpha = 0.45f)
                    } else {
                        sem.warningContainer.copy(alpha = 0.45f)
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (capabilities.isFreeformLikelyAvailable) {
                                Icons.Outlined.CheckCircle
                            } else {
                                Icons.Rounded.WarningAmber
                            },
                            contentDescription = null,
                            tint = if (capabilities.isFreeformLikelyAvailable) sem.ready else sem.warning,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = capabilities.launchStrategySummary,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = capabilities.honestLimitationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onOpenDevOptions,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_dev_options_button"),
                        ) {
                            Icon(Icons.Outlined.DeveloperMode, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_dev_options))
                        }
                    }
                }
            }
        }

        // Device Diagnostics Grid
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Device Freeform Capabilities",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    DiagnosticRow("Android Version", "${capabilities.androidVersion} (API ${capabilities.sdkInt})")
                    DiagnosticRow("Device", "${capabilities.manufacturer} ${capabilities.model}")
                    DiagnosticRow(
                        "FEATURE_FREEFORM_WINDOW_MANAGEMENT",
                        if (capabilities.hasFreeformFeature) "Present" else "Not declared",
                        positive = capabilities.hasFreeformFeature,
                    )
                    DiagnosticRow(
                        "Global: enable_freeform_support",
                        if (capabilities.freeformSettingEnabled) "Enabled (1)" else "Disabled (0)",
                        positive = capabilities.freeformSettingEnabled,
                    )
                    DiagnosticRow(
                        "Global: force_resizable_activities",
                        if (capabilities.forceResizableEnabled) "Enabled (1)" else "Disabled (0)",
                        positive = capabilities.forceResizableEnabled,
                    )
                    DiagnosticRow(
                        "Picture-in-Picture Support",
                        if (capabilities.supportsPipFeature) "Yes" else "No",
                        positive = capabilities.supportsPipFeature,
                    )
                    DiagnosticRow(
                        "Display Bounds",
                        "${capabilities.screenWidthPx}×${capabilities.screenHeightPx} px @ ${capabilities.densityDpi}dpi",
                    )
                    DiagnosticRow(
                        "Memory / Recommended Bubbles",
                        "${capabilities.availableRamMb} / ${capabilities.totalRamMb} MB (max ${capabilities.recommendedMaxActiveBubbles})",
                    )
                }
            }
        }

        // 2-App Proof-of-Concept Prototype Runner
        item {
            ProofOfConceptCard(
                discoveredApps = discoveredApps,
                pocAppAPackage = pocAppAPackage,
                pocAppBPackage = pocAppBPackage,
                sessions = sessions,
                onSelectA = onSelectPocA,
                onSelectB = onSelectPocB,
                onLaunchApp = { pkg, label -> onOpenOrRestore(pkg, label, WindowSizePreset.COMPACT) },
                onMinimizeApp = onMinimize,
            )
        }

        // Active Windows / Session Manager Header
        item {
            Text(
                text = "Active Windows Manager (${activeSessions.count { it.isOpen }} open / ${activeSessions.size} tracked)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (selectedApps.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Add applications in the Library tab to track their floating toggle state, bounds, and resize presets here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(activeSessions, key = { it.packageName }) { session ->
                WindowSessionCard(
                    session = session,
                    iconCache = iconCache,
                    onOpenOrRestore = { onOpenOrRestore(session.packageName, session.appLabel, null) },
                    onMinimize = { onMinimize(session.packageName, session.appLabel) },
                    onResizePreset = { preset -> onResizePreset(session.packageName, session.appLabel, preset) },
                    onCloseControl = { onCloseControl(session.packageName) },
                )
            }
        }

        // Permissions & Security Audit
        item {
            Text(
                text = "Permissions & Security",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionCard(
                    title = stringResource(R.string.perm_overlay_title),
                    reason = stringResource(R.string.perm_overlay_reason),
                    granted = capabilities.canDrawOverlays,
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = onGrantOverlay,
                    testTag = "perm_overlay_action",
                )
                PermissionCard(
                    title = stringResource(R.string.perm_notifications_title),
                    reason = stringResource(R.string.perm_notifications_reason),
                    granted = capabilities.hasNotificationPermission,
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = onRequestNotifications,
                    testTag = "perm_notifications_action",
                )
                PermissionCard(
                    title = stringResource(R.string.perm_visibility_title),
                    reason = stringResource(R.string.perm_visibility_reason),
                    granted = true,
                    actionLabel = null,
                    onAction = null,
                    testTag = "perm_visibility_card",
                )
                PermissionCard(
                    title = stringResource(R.string.perm_freeform_title),
                    reason = stringResource(R.string.perm_freeform_reason),
                    granted = capabilities.freeformSettingEnabled,
                    actionLabel = stringResource(R.string.action_open_dev_options),
                    onAction = onOpenDevOptions,
                    testTag = "perm_freeform_action",
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    positive: Boolean? = null,
) {
    val sem = LocalFloatHubColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = when (positive) {
                true -> sem.ready
                false -> sem.warning
                null -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.SemiBold,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun ProofOfConceptCard(
    discoveredApps: List<InstalledAppInfo>,
    pocAppAPackage: String?,
    pocAppBPackage: String?,
    sessions: Map<String, WindowSession>,
    onSelectA: (String) -> Unit,
    onSelectB: (String) -> Unit,
    onLaunchApp: (String, String) -> Unit,
    onMinimizeApp: (String, String) -> Unit,
) {
    val appA = discoveredApps.firstOrNull { it.packageName == pocAppAPackage }
        ?: discoveredApps.firstOrNull()
    val appB = discoveredApps.firstOrNull { it.packageName == pocAppBPackage }
        ?: discoveredApps.drop(1).firstOrNull()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "2-App Freeform Compatibility Test",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Pick two real installed apps to verify open → minimize → restore behavior on this exact device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (appA != null) {
                PocAppSelectorRow(
                    slotLabel = "App A",
                    selected = appA,
                    allApps = discoveredApps,
                    session = sessions[appA.packageName],
                    onSelect = onSelectA,
                    onTestLaunch = { onLaunchApp(appA.packageName, appA.label) },
                    onTestMinimize = { onMinimizeApp(appA.packageName, appA.label) },
                )
            }
            if (appB != null) {
                PocAppSelectorRow(
                    slotLabel = "App B",
                    selected = appB,
                    allApps = discoveredApps,
                    session = sessions[appB.packageName],
                    onSelect = onSelectB,
                    onTestLaunch = { onLaunchApp(appB.packageName, appB.label) },
                    onTestMinimize = { onMinimizeApp(appB.packageName, appB.label) },
                )
            }
            if (appA == null) {
                Text(
                    text = "Waiting for installed app scan to finish...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PocAppSelectorRow(
    slotLabel: String,
    selected: InstalledAppInfo,
    allApps: List<InstalledAppInfo>,
    session: WindowSession?,
    onSelect: (String) -> Unit,
    onTestLaunch: () -> Unit,
    onTestMinimize: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = "$slotLabel: ${selected.label}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    allApps.take(30).forEach { app ->
                        DropdownMenuItem(
                            text = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                onSelect(app.packageName)
                                expanded = false
                            },
                        )
                    }
                }
            }
            Text(
                text = session?.state?.displayLabel ?: "Idle",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onTestLaunch,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("poc_launch_$slotLabel"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if ((session?.openCount ?: 0) > 0) "Restore" else "Test Float")
            }
            OutlinedButton(
                onClick = onTestMinimize,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("poc_min_$slotLabel"),
            ) {
                Text("Mark Min")
            }
        }
    }
}

@Composable
private fun WindowSessionCard(
    session: WindowSession,
    iconCache: AppIconCache,
    onOpenOrRestore: () -> Unit,
    onMinimize: () -> Unit,
    onResizePreset: (WindowSizePreset) -> Unit,
    onCloseControl: () -> Unit,
) {
    val sem = LocalFloatHubColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (session.isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(20.dp),
            )
            .testTag("window_session_card_${session.packageName}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RealAppIcon(
                    packageName = session.packageName,
                    appLabel = session.appLabel,
                    iconCache = iconCache,
                    size = 42.dp,
                    circular = true,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${session.strategy.label} · ${session.sizePreset.displayName} · Opens: ${session.openCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    text = session.state.displayLabel,
                    dotColor = if (session.isOpen) MaterialTheme.colorScheme.primary else sem.ready,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (session.bounds != null) {
                Text(
                    text = "Saved bounds: [${session.bounds.left}, ${session.bounds.top}] → [${session.bounds.right}, ${session.bounds.bottom}] (${session.bounds.width()}×${session.bounds.height()} px)",
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.monoAccent,
                )
            }
            if (session.lastNote.isNotEmpty()) {
                Text(
                    text = session.lastNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onOpenOrRestore,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (session.openCount > 0) "Restore" else "Open")
                }
                OutlinedButton(
                    onClick = onMinimize,
                    enabled = session.isOpen,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Outlined.Minimize, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Minimize")
                }
                IconButton(onClick = onCloseControl) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_window),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WindowSizePreset.entries.forEach { preset ->
                    val active = session.sizePreset == preset
                    OutlinedButton(
                        onClick = { onResizePreset(preset) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    reason: String,
    granted: Boolean,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    testTag: String,
) {
    val sem = LocalFloatHubColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.Security,
                contentDescription = null,
                tint = if (granted) sem.ready else sem.warning,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!granted && actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
