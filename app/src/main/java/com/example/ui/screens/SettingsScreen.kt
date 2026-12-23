package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.apps.AppIconCache
import com.example.data.local.FloatHubPreferences
import com.example.data.local.FloatingAppEntity
import com.example.data.local.WindowSizePreset
import com.example.data.system.DeviceCapabilities
import com.example.ui.components.RealAppIcon
import com.example.ui.theme.LocalFloatHubColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: FloatHubPreferences,
    capabilities: DeviceCapabilities,
    selectedApps: List<FloatingAppEntity>,
    iconCache: AppIconCache,
    onBubbleSizeChange: (Int) -> Unit,
    onBubbleOpacityChange: (Float) -> Unit,
    onEdgeSnappingChange: (Boolean) -> Unit,
    onDefaultPresetChange: (WindowSizePreset) -> Unit,
    onRememberPositionsChange: (Boolean) -> Unit,
    onShowControlStripChange: (Boolean) -> Unit,
    onMaxActiveBubblesChange: (Int) -> Unit,
    onToggleAppBubble: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = LocalFloatHubColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Floating Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Changes update active overlay bubbles immediately",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Live Interactive Bubble Preview
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(22.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Live Bubble Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${preferences.bubbleSizeDp}dp · ${(preferences.bubbleOpacity * 100).roundToInt()}% opacity",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (preferences.edgeSnapping) "Edge snapping enabled" else "Free placement",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(if (preferences.edgeSnapping) Alignment.CenterEnd else Alignment.CenterEnd)
                            .alpha(preferences.bubbleOpacity)
                            .size(preferences.bubbleSizeDp.dp)
                            .clip(CircleShape)
                            .background(Color(0xDF0E182B))
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_floathub_logo_1798030294646),
                            contentDescription = "Preview floating bubble",
                            modifier = Modifier
                                .size((preferences.bubbleSizeDp - 14).dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }

        // Bubble Appearance Card
        item {
            SettingsCard(title = "Bubble Appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Bubble Size", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${preferences.bubbleSizeDp} dp",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = preferences.bubbleSizeDp.toFloat(),
                        onValueChange = { onBubbleSizeChange(it.roundToInt()) },
                        valueRange = 44f..76f,
                        steps = 7,
                        modifier = Modifier.testTag("settings_bubble_size_slider"),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Bubble Opacity", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${(preferences.bubbleOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = preferences.bubbleOpacity,
                        onValueChange = onBubbleOpacityChange,
                        valueRange = 0.45f..1.0f,
                        modifier = Modifier.testTag("settings_bubble_opacity_slider"),
                    )
                }

                SettingsSwitchRow(
                    title = "Edge Snapping",
                    subtitle = "Smoothly dock dragged bubbles to the nearest screen edge",
                    checked = preferences.edgeSnapping,
                    onCheckedChange = onEdgeSnappingChange,
                    testTag = "settings_edge_snap_switch",
                )
            }
        }

        // Window Behavior Card
        item {
            SettingsCard(title = "Floating Window Behavior") {
                SettingsSwitchRow(
                    title = "Remember Window Positions",
                    subtitle = "Restore saved freeform bounds when reopening an app",
                    checked = preferences.rememberWindowPositions,
                    onCheckedChange = onRememberPositionsChange,
                    testTag = "settings_remember_pos_switch",
                )
                SettingsSwitchRow(
                    title = "Window Control Strip",
                    subtitle = "Show draggable S/M/L/Max/Minimize bar when an app is launched",
                    checked = preferences.showWindowControlStrip,
                    onCheckedChange = onShowControlStripChange,
                    testTag = "settings_control_strip_switch",
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Max Simultaneous Bubbles", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Device RAM recommends up to ${capabilities.recommendedMaxActiveBubbles}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (preferences.maxActiveBubbles > capabilities.recommendedMaxActiveBubbles) {
                                sem.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onMaxActiveBubblesChange(preferences.maxActiveBubbles - 1) },
                            enabled = preferences.maxActiveBubbles > 1,
                            modifier = Modifier.testTag("settings_max_bubbles_minus"),
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease max bubbles")
                        }
                        Text(
                            text = preferences.maxActiveBubbles.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { onMaxActiveBubblesChange(preferences.maxActiveBubbles + 1) },
                            enabled = preferences.maxActiveBubbles < 10,
                            modifier = Modifier.testTag("settings_max_bubbles_plus"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Increase max bubbles")
                        }
                    }
                }
            }
        }

        // Default Window Size Presets
        item {
            SettingsCard(title = "Default Window Size") {
                WindowSizePreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDefaultPresetChange(preset) }
                            .padding(vertical = 4.dp)
                            .testTag("settings_preset_${preset.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = preferences.defaultWindowPreset == preset,
                            onClick = { onDefaultPresetChange(preset) },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${preset.displayName} (${(preset.widthFraction * 100).toInt()}% × ${(preset.heightFraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Individual Bubble Toggles
        if (selectedApps.isNotEmpty()) {
            item {
                Text(
                    text = "Individual App Bubbles",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(selectedApps, key = { it.packageName }) { app ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RealAppIcon(
                            packageName = app.packageName,
                            appLabel = app.appLabel,
                            iconCache = iconCache,
                            size = 38.dp,
                            circular = true,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (app.bubbleEnabled) "Visible when overlay is active" else "Hidden from overlay",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = app.bubbleEnabled,
                            onCheckedChange = { onToggleAppBubble(app.packageName, app.bubbleEnabled) },
                        )
                    }
                }
            }
        }

        // Architecture Note
        item {
            SettingsCard(title = "Technical Architecture Note") {
                Text(
                    text = "Float Hub never creates fake app screens or bypasses Android security. " +
                        "Floating bubbles use SYSTEM_ALERT_WINDOW via a foreground service. " +
                        "Real target apps launch using legitimate public ActivityOptions.setLaunchBounds() " +
                        "and FLAG_ACTIVITY_LAUNCH_ADJACENT / task-preserving flags, respecting each device's " +
                        "freeform OS policy and target app resizeMode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
