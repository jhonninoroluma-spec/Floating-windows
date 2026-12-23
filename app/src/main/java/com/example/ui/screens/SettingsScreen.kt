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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.components.liquidGlass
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
                    text = "Liquid Glass Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Updates live floating bubbles, bottom × orb & edge-resize grip",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Live Liquid Glass Bubble + Bottom Dismiss Orb Preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        accentTint = MaterialTheme.colorScheme.primary,
                        elevated = true,
                    )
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
                        text = if (preferences.edgeSnapping) "Edge snapping · Drag to × to remove" else "Free placement · Drag to × to remove",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Specular Liquid Glass Bubble Preview
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = if (preferences.edgeSnapping) 0.dp else 18.dp)
                        .alpha(preferences.bubbleOpacity)
                        .size(preferences.bubbleSizeDp.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            accentTint = Color(0xFF38BDF8),
                            elevated = true,
                            borderWidth = 1.6.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_floathub_logo_1798030294646),
                        contentDescription = "Preview Liquid Glass floating bubble",
                        modifier = Modifier
                            .size((preferences.bubbleSizeDp - 14).dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 3.dp)
                            .size(width = (preferences.bubbleSizeDp * 0.56f).dp, height = 10.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                                ),
                            ),
                    )
                }
            }
        }

        // Bubble Appearance Card
        item {
            SettingsGlassCard(title = "Bubble Appearance") {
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
            SettingsGlassCard(title = "Floating Window Behavior") {
                SettingsSwitchRow(
                    title = "Remember Window Positions",
                    subtitle = "Restore saved freeform bounds when reopening an app",
                    checked = preferences.rememberWindowPositions,
                    onCheckedChange = onRememberPositionsChange,
                    testTag = "settings_remember_pos_switch",
                )
                SettingsSwitchRow(
                    title = "Edge Resize Handle",
                    subtitle = "Show sleek corner glass handle (⤢) on the floating window edge to drag-resize",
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
            SettingsGlassCard(title = "Default Floating Window Size") {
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

        if (selectedApps.isNotEmpty()) {
            item {
                Text(
                    text = "Individual App Bubbles",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(selectedApps, key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(18.dp))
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
                            if (app.bubbleEnabled) "Visible when overlay is active" else "Hidden — toggle on to restore bubble",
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

        item {
            SettingsGlassCard(title = "Gesture & Freeform Note") {
                Text(
                    text = "• Tap any bubble to launch the real app with freeform floating bounds without leaving your current app.\n" +
                        "• Drag the Liquid Glass corner handle (⤢) at the edge of the open window to resize smoothly.\n" +
                        "• Drag any floating bubble down to the center-bottom × orb to hide/remove it.\n" +
                        "• On devices where OS Freeform Windows is disabled, enable 'Enable freeform windows' and 'Force activities to be resizable' in Developer Options so Chrome stays visible underneath.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun SettingsGlassCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .padding(16.dp),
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
