package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppDestination
import com.example.ui.FloatHubViewModel
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.liquidGlass
import com.example.ui.screens.HubScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WindowsScreen
import com.example.ui.theme.FloatHubTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FloatHubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FloatHubTheme {
                FloatHubRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshCapabilities()
    }
}

@Composable
private fun FloatHubRoot(viewModel: FloatHubViewModel) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.HUB) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedApps by viewModel.selectedApps.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val isOverlayRunning by viewModel.isOverlayRunning.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val filteredLibraryApps by viewModel.filteredLibraryApps.collectAsStateWithLifecycle()
    val lastEvent by viewModel.lastEvent.collectAsStateWithLifecycle()
    val pocAppA by viewModel.pocAppAPackage.collectAsStateWithLifecycle()
    val pocAppB by viewModel.pocAppBPackage.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshCapabilities()
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.openNotificationSettings()
        }
    }

    LaunchedEffect(lastEvent?.id) {
        val ev = lastEvent ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(ev.message)
        viewModel.clearLastEvent()
    }

    BackHandler(enabled = currentDestination != AppDestination.HUB) {
        currentDestination = AppDestination.HUB
    }

    LiquidGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideLayout = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isWideLayout) {
                        LiquidGlassBottomDock(
                            currentDestination = currentDestination,
                            onSelect = { currentDestination = it },
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isWideLayout) {
                        NavigationRail(containerColor = Color.Transparent) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = destinationIcon(dest, selected),
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Crossfade(
                        targetState = currentDestination,
                        label = "screen_crossfade",
                        modifier = Modifier.weight(1f),
                    ) { dest ->
                        when (dest) {
                            AppDestination.HUB -> HubScreen(
                                selectedApps = selectedApps,
                                sessions = sessions,
                                capabilities = capabilities,
                                preferences = preferences,
                                isOverlayRunning = isOverlayRunning,
                                iconCache = viewModel.iconCache,
                                isWideLayout = isWideLayout,
                                onToggleOverlay = {
                                    if (!capabilities.hasNotificationPermission &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.toggleOverlayService()
                                },
                                onNavigateLibrary = { currentDestination = AppDestination.LIBRARY },
                                onNavigateWindows = { currentDestination = AppDestination.WINDOWS },
                                onNavigateSettings = { currentDestination = AppDestination.SETTINGS },
                                onLaunchOrToggleApp = viewModel::launchOrToggleApp,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleBubbleEnabled = viewModel::toggleBubbleEnabled,
                                onRemoveApp = viewModel::removeApp,
                                onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                            )

                            AppDestination.LIBRARY -> LibraryScreen(
                                libraryState = libraryState,
                                filteredApps = filteredLibraryApps,
                                selectedApps = selectedApps,
                                iconCache = viewModel.iconCache,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setLibraryFilter,
                                onRefresh = viewModel::refreshCapabilitiesAndApps,
                                onToggleSelect = viewModel::toggleAppSelected,
                                onToggleFavorite = viewModel::toggleFavorite,
                            )

                            AppDestination.WINDOWS -> WindowsScreen(
                                capabilities = capabilities,
                                selectedApps = selectedApps,
                                discoveredApps = libraryState.apps,
                                sessions = sessions,
                                pocAppAPackage = pocAppA,
                                pocAppBPackage = pocAppB,
                                iconCache = viewModel.iconCache,
                                onRefreshCapabilities = viewModel::refreshCapabilities,
                                onOpenOrRestore = viewModel::openOrRestoreApp,
                                onMinimize = viewModel::minimizeApp,
                                onResizePreset = viewModel::resizeApp,
                                onCloseControl = viewModel::closeControlStrip,
                                onSelectPocA = viewModel::selectPocAppA,
                                onSelectPocB = viewModel::selectPocAppB,
                                onGrantOverlay = viewModel::openOverlayPermissionSettings,
                                onRequestNotifications = requestNotifications,
                                onOpenDevOptions = viewModel::openDeveloperOptions,
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                capabilities = capabilities,
                                selectedApps = selectedApps,
                                iconCache = viewModel.iconCache,
                                onBubbleSizeChange = viewModel::setBubbleSizeDp,
                                onBubbleOpacityChange = viewModel::setBubbleOpacity,
                                onEdgeSnappingChange = viewModel::setEdgeSnapping,
                                onDefaultPresetChange = viewModel::setDefaultWindowPreset,
                                onRememberPositionsChange = viewModel::setRememberWindowPositions,
                                onShowControlStripChange = viewModel::setShowWindowControlStrip,
                                onMaxActiveBubblesChange = viewModel::setMaxActiveBubbles,
                                onToggleAppBubble = viewModel::toggleBubbleEnabled,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomDock(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(30.dp),
                    elevated = true,
                    borderWidth = 1.2.dp,
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppDestination.entries.forEach { dest ->
                val selected = currentDestination == dest
                val itemModifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .then(
                        if (selected) {
                            Modifier.liquidGlass(
                                shape = RoundedCornerShape(22.dp),
                                accentTint = MaterialTheme.colorScheme.primary,
                                elevated = true,
                                borderWidth = 1.dp,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(dest) }
                    .padding(vertical = 8.dp)
                    .testTag("nav_${dest.name.lowercase()}")

                Column(
                    modifier = itemModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = destinationIcon(dest, selected),
                        contentDescription = dest.label,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun destinationIcon(destination: AppDestination, selected: Boolean) = when (destination) {
    AppDestination.HUB -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    AppDestination.LIBRARY -> if (selected) Icons.Rounded.Apps else Icons.Outlined.Apps
    AppDestination.WINDOWS -> if (selected) Icons.Rounded.Layers else Icons.Outlined.Layers
    AppDestination.SETTINGS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
}
