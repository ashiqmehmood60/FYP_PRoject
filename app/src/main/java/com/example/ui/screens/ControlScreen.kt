package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Device
import com.example.data.Garden
import com.example.data.IrrigationMode
import com.example.data.UiState
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.formatTimeCompact
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralStop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WaterBlue
import com.example.ui.theme.WaterBlueDeep
import kotlin.math.roundToInt

@Composable
fun ControlScreen(
    gardensState: UiState<List<Garden>>,
    devicesState: UiState<List<Device>>,
    selectedDeviceId: String?,
    nowEpochMs: Long,
    onSelectDevice: (String) -> Unit,
    onUpdateIrrigation: (deviceId: String, mode: IrrigationMode, manualPumpOn: Boolean, startT: Int, stopT: Int) -> Unit,
    onOpenGardens: () -> Unit,
    onStartDemoMode: () -> Unit,
) {
    val gardens = (gardensState as? UiState.Success)?.data ?: emptyList()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val activeDevice = devices.firstOrNull { it.id == selectedDeviceId } ?: devices.firstOrNull()
    val activeGarden = gardens.firstOrNull { it.id == activeDevice?.gardenId }
    val isAnyOnline = activeDevice?.checkOnline(nowEpochMs) == true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Control",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (activeGarden != null) {
                        "Manage safe irrigation overrides for ${activeGarden.name}"
                    } else {
                        "Switch between Automatic and Manual watering safely"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                if (activeDevice != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ConnectionStatusPill(
                        isOnline = isAnyOnline,
                        lastUpdatedText = formatTimeCompact(activeDevice.lastSeenAt?.toDate()?.time),
                    )
                }
            }
        }

        if (devicesState is UiState.Loading) {
            item { LoadingStateCard("Loading pump controls…") }
            return@LazyColumn
        }
        if (devicesState is UiState.Error) {
            item { ErrorStateCard(devicesState.message) }
        }
        if (devices.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No pumps to control yet",
                    message = "Add an ESP32 controller or start Demo mode to try Automatic and Manual irrigation controls.",
                    icon = Icons.Rounded.Tune,
                    primaryActionLabel = "Add Garden & Device",
                    onPrimaryAction = onOpenGardens,
                    secondaryActionLabel = "Start Demo Mode",
                    onSecondaryAction = onStartDemoMode,
                )
            }
            return@LazyColumn
        }

        // Quick Zone Override Cards (matches attached Screenshot #1!)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurfaceElevated,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    devices.forEachIndexed { idx, device ->
                        ZoneOverrideRow(
                            device = device,
                            selected = device.id == activeDevice?.id,
                            onSelect = { onSelectDevice(device.id) },
                            onAuto = {
                                onUpdateIrrigation(
                                    device.id,
                                    IrrigationMode.AUTO,
                                    false,
                                    device.startThreshold.toInt(),
                                    device.stopThreshold.toInt(),
                                )
                            },
                            onWater = {
                                onUpdateIrrigation(
                                    device.id,
                                    IrrigationMode.MANUAL,
                                    true,
                                    device.startThreshold.toInt(),
                                    device.stopThreshold.toInt(),
                                )
                            },
                            onStop = {
                                onUpdateIrrigation(
                                    device.id,
                                    IrrigationMode.MANUAL,
                                    false,
                                    device.startThreshold.toInt(),
                                    device.stopThreshold.toInt(),
                                )
                            },
                        )
                        if (idx != devices.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(ObsidianBorder)
                            )
                        }
                    }
                }
            }
        }

        // Detailed Settings Card for Selected Device
        if (activeDevice != null) {
            item {
                IrrigationThresholdCard(
                    device = activeDevice,
                    onSaveSettings = { mode, manualPumpOn, startT, stopT ->
                        onUpdateIrrigation(activeDevice.id, mode, manualPumpOn, startT, stopT)
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ZoneOverrideRow(
    device: Device,
    selected: Boolean,
    onSelect: () -> Unit,
    onAuto: () -> Unit,
    onWater: () -> Unit,
    onStop: () -> Unit,
) {
    val isAuto = device.parsedMode == IrrigationMode.AUTO
    val isManualWater = !isAuto && device.manualPumpOn
    val isManualStop = !isAuto && !device.manualPumpOn
    val pumpActive = device.lastPumpOn || isManualWater

    val statusSubtitle = when {
        isAuto && device.lastPumpOn -> "Automatic · Watering now"
        isAuto -> "Automatic · Watching soil"
        isManualWater -> "Manual · Watering"
        else -> "Manually stopped"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (pumpActive) WaterBlueDeep else ObsidianSurfaceHighest)
                    .border(
                        width = if (selected) 1.5.dp else 0.dp,
                        color = if (selected) EmeraldBright else Color.Transparent,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WaterDrop,
                    contentDescription = device.name,
                    tint = if (pumpActive) WaterBlue else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                )
                Text(
                    text = statusSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (pumpActive) EmeraldDarkPill else ObsidianSurfaceHighest,
            ) {
                Text(
                    text = if (pumpActive) "ON" else "OFF",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (pumpActive) EmeraldBright else TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Segmented AUTO / WATER / STOP override bar matching reference screenshot #1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianBackground)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentOverrideButton(
                label = "AUTO",
                active = isAuto,
                activeColor = EmeraldBright,
                activeTextColor = Color(0xFF06210F),
                onClick = onAuto,
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_auto_${device.id}"),
            )
            SegmentOverrideButton(
                label = "WATER",
                active = isManualWater,
                activeColor = WaterBlue,
                activeTextColor = Color(0xFF042235),
                onClick = onWater,
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_water_${device.id}"),
            )
            SegmentOverrideButton(
                label = "STOP",
                active = isManualStop,
                activeColor = CoralStop,
                activeTextColor = Color.White,
                onClick = onStop,
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_stop_${device.id}"),
            )
        }
    }
}

@Composable
private fun SegmentOverrideButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) activeColor else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (active) activeTextColor else TextSecondary,
        )
    }
}

@Composable
private fun IrrigationThresholdCard(
    device: Device,
    onSaveSettings: (mode: IrrigationMode, manualPumpOn: Boolean, startT: Int, stopT: Int) -> Unit,
) {
    var startValue by remember(device.id) { mutableFloatStateOf(device.startThreshold.toFloat()) }
    var stopValue by remember(device.id) { mutableFloatStateOf(device.stopThreshold.toFloat()) }

    LaunchedEffect(device.startThreshold, device.stopThreshold) {
        startValue = device.startThreshold.toFloat()
        stopValue = device.stopThreshold.toFloat()
    }

    val startInt = startValue.roundToInt()
    val stopInt = stopValue.roundToInt()
    val isValidRange = startInt < stopInt
    val isManual = device.parsedMode == IrrigationMode.MANUAL

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Settings for ${device.name}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Auto / Manual Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianBackground)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isManual) "Manual mode" else "Automatic mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (isManual) "You control the pump ON/OFF" else "ESP32 waters based on soil moisture",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                Switch(
                    checked = !isManual,
                    onCheckedChange = { useAuto ->
                        onSaveSettings(
                            if (useAuto) IrrigationMode.AUTO else IrrigationMode.MANUAL,
                            if (useAuto) false else device.manualPumpOn,
                            startInt.coerceAtMost(stopInt - 1),
                            stopInt,
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF06210F),
                        checkedTrackColor = EmeraldBright,
                    ),
                    modifier = Modifier.testTag("auto_manual_switch"),
                )
            }

            // Manual-only Pump ON/OFF Button
            if (isManual) {
                Spacer(modifier = Modifier.height(14.dp))
                val pumpOn = device.manualPumpOn
                Button(
                    onClick = {
                        onSaveSettings(IrrigationMode.MANUAL, !pumpOn, startInt, stopInt)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pumpOn) CoralStop else WaterBlue,
                        contentColor = if (pumpOn) Color.White else Color(0xFF042235),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("manual_pump_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (pumpOn) "Turn Pump OFF" else "Turn Pump ON",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Start watering below X%
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Start watering below",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "$startInt%",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmberWarn,
                )
            }
            Slider(
                value = startValue,
                onValueChange = { startValue = it },
                valueRange = 5f..90f,
                colors = SliderDefaults.colors(
                    thumbColor = AmberWarn,
                    activeTrackColor = AmberWarn,
                    inactiveTrackColor = AmberDeep,
                ),
                modifier = Modifier.testTag("start_threshold_slider"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Stop watering above Y%
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Stop watering above",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "$stopInt%",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldBright,
                )
            }
            Slider(
                value = stopValue,
                onValueChange = { stopValue = it },
                valueRange = 10f..95f,
                colors = SliderDefaults.colors(
                    thumbColor = EmeraldBright,
                    activeTrackColor = EmeraldBright,
                    inactiveTrackColor = EmeraldDarkPill,
                ),
                modifier = Modifier.testTag("stop_threshold_slider"),
            )

            if (!isValidRange) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Start watering % must be less than stop watering %.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralStop,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    onSaveSettings(device.parsedMode, device.manualPumpOn, startInt, stopInt)
                },
                enabled = isValidRange,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldBright,
                    contentColor = Color(0xFF06210F),
                    disabledContainerColor = ObsidianSurfaceHighest,
                    disabledContentColor = TextSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_thresholds_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Save Watering Levels",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}
