package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.apps.AppIconCache
import com.example.data.local.FloatHubPreferences
import com.example.data.local.FloatingAppEntity
import com.example.data.system.DeviceCapabilities
import com.example.ui.components.RealAppIcon
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFloatHubColors
import com.example.window.WindowSession

@Composable
fun HubScreen(
    selectedApps: List<FloatingAppEntity>,
    sessions: Map<String, WindowSession>,
    capabilities: DeviceCapabilities,
    preferences: FloatHubPreferences,
    isOverlayRunning: Boolean,
    iconCache: AppIconCache,
    isWideLayout: Boolean,
    onToggleOverlay: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigateWindows: () -> Unit,
    onNavigateSettings: () -> Unit,
    onLaunchOrToggleApp: (String, String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onToggleBubbleEnabled: (String, Boolean) -> Unit,
    onRemoveApp: (String) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = LocalFloatHubColors.current
    val activeSessions = sessions.values.filter { it.isOpen }
    val enabledCount = selectedApps.count { it.bubbleEnabled }
    val gridColumns = if (isWideLayout) GridCells.Adaptive(minSize = 210.dp) else GridCells.Fixed(2)

    LazyVerticalGrid(
        columns = gridColumns,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Brand Hero Banner
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCommandCard(
                capabilities = capabilities,
                isOverlayRunning = isOverlayRunning,
                enabledBubblesCount = enabledCount,
                activeWindowsCount = activeSessions.size,
                onToggleOverlay = onToggleOverlay,
                onAddApps = onNavigateLibrary,
                onOpenWindows = onNavigateWindows,
            )
        }

        // Permission / Freeform warning strip if overlay permission is missing
        if (!capabilities.canDrawOverlays) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_permission_banner"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = sem.warningContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = sem.warning,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Overlay Permission Required",
                                style = MaterialTheme.typography.titleSmall,
                                color = sem.warning,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Grant Display Over Other Apps to show floating app bubbles above Chrome and other apps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenOverlaySettings,
                            modifier = Modifier.testTag("grant_overlay_button"),
                        ) {
                            Text(stringResource(R.string.action_grant))
                        }
                    }
                }
            }
        }

        // Quick Action Row
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickShortcutCard(
                    title = "Add Apps",
                    subtitle = "${selectedApps.size} selected",
                    icon = Icons.Outlined.Add,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_add_apps_card"),
                    onClick = onNavigateLibrary,
                )
                QuickShortcutCard(
                    title = "Windows",
                    subtitle = if (capabilities.isFreeformLikelyAvailable) "Freeform OK" else "Check OS",
                    icon = Icons.Outlined.Layers,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_windows_card"),
                    onClick = onNavigateWindows,
                )
                QuickShortcutCard(
                    title = "Bubbles",
                    subtitle = "${preferences.bubbleSizeDp}dp · ${(preferences.bubbleOpacity * 100).toInt()}%",
                    icon = Icons.Outlined.Tune,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_settings_card"),
                    onClick = onNavigateSettings,
                )
            }
        }

        // Active Windows Strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            AnimatedVisibility(
                visible = activeSessions.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Active Sessions",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigateWindows() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(activeSessions, key = { it.packageName }) { session ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        onLaunchOrToggleApp(session.packageName, session.appLabel)
                                    }
                                    .testTag("active_session_${session.packageName}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RealAppIcon(
                                        packageName = session.packageName,
                                        appLabel = session.appLabel,
                                        iconCache = iconCache,
                                        size = 32.dp,
                                        circular = true,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = session.appLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${session.state.displayLabel} · Tap to minimize",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section Header: Selected Apps
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Selected Applications",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap any app to open or toggle its real floating window",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selectedApps.isNotEmpty()) {
                    StatusPill(
                        text = "$enabledCount/${preferences.maxActiveBubbles} live",
                        dotColor = if (isOverlayRunning) sem.ready else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (selectedApps.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyHubCard(onAddApps = onNavigateLibrary, onOpenCompat = onNavigateWindows)
            }
        } else {
            items(selectedApps, key = { it.packageName }) { app ->
                val session = sessions[app.packageName]
                SelectedAppGridCard(
                    app = app,
                    session = session,
                    iconCache = iconCache,
                    onTapLaunch = { onLaunchOrToggleApp(app.packageName, app.appLabel) },
                    onToggleFavorite = { onToggleFavorite(app.packageName, app.isFavorite) },
                    onToggleBubble = { onToggleBubbleEnabled(app.packageName, app.bubbleEnabled) },
                    onRemove = { onRemoveApp(app.packageName) },
                )
            }
        }

        // Compact Compatibility / Security Footer Strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(18.dp),
                    )
                    .clickable { onNavigateWindows() }
                    .testTag("hub_compatibility_footer"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (capabilities.isFreeformLikelyAvailable) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Outlined.Security
                        },
                        contentDescription = null,
                        tint = if (capabilities.isFreeformLikelyAvailable) sem.ready else sem.warning,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Android ${capabilities.androidVersion} (API ${capabilities.sdkInt}) · ${capabilities.manufacturer} ${capabilities.model}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = capabilities.launchStrategySummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCommandCard(
    capabilities: DeviceCapabilities,
    isOverlayRunning: Boolean,
    enabledBubblesCount: Int,
    activeWindowsCount: Int,
    onToggleOverlay: () -> Unit,
    onAddApps: () -> Unit,
    onOpenWindows: () -> Unit,
) {
    val sem = LocalFloatHubColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                shape = RoundedCornerShape(26.dp),
            ),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hub_hero_1798030294948),
            contentDescription = stringResource(R.string.cd_hero_background),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(214.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(214.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE8070C16),
                            Color(0xBF091224),
                            Color(0x5A0A1428),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(214.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_floathub_logo_1798030294646),
                        contentDescription = stringResource(R.string.cd_floathub_logo),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "FLOAT HUB",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFEAF2FF),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "REAL APP BUBBLE LAUNCHER",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7DD3FC),
                        )
                    }
                }

                StatusPill(
                    text = if (isOverlayRunning) "Overlay Live" else "Paused",
                    dotColor = if (isOverlayRunning) sem.ready else Color(0xFF94A8C7),
                    containerColor = Color(0xCC0B1220),
                    contentColor = Color(0xFFEAF2FF),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HeroStat(value = enabledBubblesCount.toString(), label = "Bubbles")
                HeroStat(value = activeWindowsCount.toString(), label = "Active")
                HeroStat(
                    value = if (capabilities.isFreeformLikelyAvailable) "OS OK" else "Fallback",
                    label = "Freeform",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onToggleOverlay,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("toggle_overlay_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOverlayRunning) sem.danger else Color(0xFF38BDF8),
                        contentColor = if (isOverlayRunning) Color.White else Color(0xFF082F49),
                    ),
                ) {
                    Icon(
                        imageVector = if (isOverlayRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOverlayRunning) {
                            stringResource(R.string.action_stop_bubbles)
                        } else {
                            stringResource(R.string.action_start_bubbles)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = if (enabledBubblesCount == 0) onAddApps else onOpenWindows,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_secondary_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0x880B1220),
                        contentColor = Color(0xFFEAF2FF),
                    ),
                ) {
                    Icon(
                        imageVector = if (enabledBubblesCount == 0) Icons.Outlined.Add else Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (enabledBubblesCount == 0) "Add Apps" else "Inspector",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFEAF2FF),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF94A8C7),
        )
    }
}

@Composable
private fun QuickShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SelectedAppGridCard(
    app: FloatingAppEntity,
    session: WindowSession?,
    iconCache: AppIconCache,
    onTapLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBubble: () -> Unit,
    onRemove: () -> Unit,
) {
    val sem = LocalFloatHubColors.current
    val isOpen = session?.isOpen == true

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isOpen) 1.5.dp else 1.dp,
                color = if (isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp),
            )
            .clickable { onTapLaunch() }
            .testTag("selected_app_card_${app.packageName}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOpen) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box {
                    RealAppIcon(
                        packageName = app.packageName,
                        appLabel = app.appLabel,
                        iconCache = iconCache,
                        size = 46.dp,
                    )
                    if (app.bubbleEnabled) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(if (isOpen) MaterialTheme.colorScheme.primary else sem.ready)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_btn_${app.packageName}"),
                ) {
                    Icon(
                        imageVector = if (app.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.cd_favorite_toggle, app.appLabel),
                        tint = if (app.isFavorite) sem.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = app.appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = session?.state?.displayLabel ?: if (app.bubbleEnabled) "Bubble Ready" else "Bubble Hidden",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(
                    checked = app.bubbleEnabled,
                    onCheckedChange = { onToggleBubble() },
                    modifier = Modifier.testTag("bubble_switch_${app.packageName}"),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_btn_${app.packageName}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove_app, app.appLabel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHubCard(
    onAddApps: () -> Unit,
    onOpenCompat: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.BubbleChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = "Your Floating Dock Is Empty",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Pick real installed apps from the Library to spawn individual draggable floating bubbles over Chrome or any other app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAddApps,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_add_apps_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browse Library")
                }
                OutlinedButton(
                    onClick = onOpenCompat,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_check_compat_button"),
                ) {
                    Text("Check Device")
                }
            }
        }
    }
}
