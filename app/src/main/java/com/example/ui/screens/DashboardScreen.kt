package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Device
import com.example.data.Garden
import com.example.data.SensorReading
import com.example.data.UiState
import com.example.data.VERY_DRY_SOIL_THRESHOLD
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.MiniSparkline
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralStop
import com.example.ui.theme.DemoDeep
import com.example.ui.theme.DemoPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WaterBlue
import com.example.ui.theme.WaterBlueDeep
import java.util.Locale

@Composable
fun DashboardScreen(
    gardensState: UiState<List<Garden>>,
    devicesState: UiState<List<Device>>,
    readingsState: UiState<List<SensorReading>>,
    selectedGardenId: String?,
    selectedDeviceId: String?,
    unreadAlertCount: Int,
    demoSimulatorRunning: Boolean,
    nowEpochMs: Long,
    onSelectDevice: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSeedDemoGarden: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenGardens: () -> Unit,
    onOpenControl: () -> Unit,
    onOpenEsp32Code: (Device?) -> Unit,
    onSignOut: () -> Unit,
) {
    val gardens = (gardensState as? UiState.Success)?.data ?: emptyList()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val readings = (readingsState as? UiState.Success)?.data ?: emptyList()

    val activeDevice = devices.firstOrNull { it.id == selectedDeviceId } ?: devices.firstOrNull()
    val activeGarden = gardens.firstOrNull { it.id == (activeDevice?.gardenId ?: selectedGardenId) }
        ?: gardens.firstOrNull()

    val isOnline = activeDevice?.checkOnline(nowEpochMs) == true
    val lastUpdatedMs = activeDevice?.lastSeenAt?.toDate()?.time
    val recentDeviceMoisture = readings
        .filter { activeDevice != null && it.deviceId == activeDevice.id }
        .take(18)
        .reversed()
        .map { it.soilMoisture.toFloat() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Header Bar (matches attached screenshot style)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(EmeraldDeep)
                            .border(1.5.dp, EmeraldBright, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "SF",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldBright,
                        )
                    }
                    Column {
                        Text(
                            text = "SMART FARM",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = "MONITOR",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        IconButton(
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ObsidianSurfaceElevated)
                                .border(1.dp, ObsidianBorder, CircleShape)
                                .testTag("dashboard_alerts_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "View alerts",
                                tint = TextPrimary,
                            )
                        }
                        if (unreadAlertCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(CoralStop)
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ObsidianSurfaceElevated)
                            .border(1.dp, ObsidianBorder, CircleShape)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = TextPrimary,
                        )
                    }
                }
            }
        }

        // Loading / Error States
        if (gardensState is UiState.Loading || devicesState is UiState.Loading) {
            item { LoadingStateCard("Loading your gardens and sensors…") }
            return@LazyColumn
        }
        if (gardensState is UiState.Error) {
            item { ErrorStateCard(gardensState.message) }
        }
        if (devicesState is UiState.Error) {
            item { ErrorStateCard(devicesState.message) }
        }

        // Empty State (no gardens or devices yet)
        if (gardens.isEmpty() || devices.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                EmptyStateCard(
                    title = if (gardens.isEmpty()) "Welcome to your Smart Farm" else "Add your first controller",
                    message = if (gardens.isEmpty()) {
                        "Create a garden and connect your ESP32 controller, or start Demo mode to explore live moisture charts and pump controls right away."
                    } else {
                        "Your garden is ready. Add an ESP32 controller to get a secret device key, or turn on Demo mode to test right now."
                    },
                    primaryActionLabel = if (gardens.isEmpty()) "Add Garden & Device" else "Add Device",
                    onPrimaryAction = onOpenGardens,
                    secondaryActionLabel = "Start Demo Mode",
                    onSecondaryAction = { onToggleDemoMode(true) },
                )
            }
            return@LazyColumn
        }

        // Vibrant Emerald Hero Garden Card (directly inspired by attached screenshot!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(EmeraldBright, EmeraldPrimary, EmeraldDeep)
                        )
                    )
                    .padding(22.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (activeGarden?.cropName?.takeIf { it.isNotBlank() }?.uppercase() ?: "YOUR GARDEN"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeGarden?.name ?: "My Garden",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White,
                            ) {
                                Text(
                                    text = if (activeDevice?.lastPumpOn == true) "Watering now" else "Pump ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldDeep,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.25f),
                            ) {
                                Text(
                                    text = when {
                                        demoSimulatorRunning || activeDevice?.demoMode == true -> "Demo"
                                        isOnline -> "Live"
                                        else -> "Offline"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.Eco,
                        contentDescription = "Healthy crop leaf",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
        }

        // Connection Status Pill + Demo Label
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConnectionStatusPill(
                    isOnline = isOnline,
                    lastUpdatedText = formatTimeShort(lastUpdatedMs),
                )
                if (activeDevice?.demoMode == true || demoSimulatorRunning) {
                    DemoDataBadge()
                }
            }
        }

        // Device Switcher Chips when multiple devices exist
        if (devices.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    devices.forEach { device ->
                        val selected = device.id == activeDevice?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDevice(device.id) },
                            label = {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkPill,
                                selectedLabelColor = EmeraldBright,
                                containerColor = ObsidianSurfaceElevated,
                                labelColor = TextSecondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = EmeraldBright,
                            ),
                            modifier = Modifier.testTag("select_device_chip_${device.id}"),
                        )
                    }
                }
            }
        }

        // Demo Mode Simulator Toggle Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (demoSimulatorRunning) DemoPurple.copy(alpha = 0.6f) else ObsidianBorder,
                        RoundedCornerShape(22.dp),
                    ),
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurfaceElevated,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (demoSimulatorRunning) DemoPurple else DemoDeep),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = "Demo mode",
                            tint = if (demoSimulatorRunning) Color(0xFF1E103D) else DemoPurple,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Demo Mode Simulator",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (demoSimulatorRunning) {
                                "Sending fake readings every 5s (labeled Demo)"
                            } else {
                                "Test charts, pump controls & alerts without ESP32"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = demoSimulatorRunning,
                        onCheckedChange = onToggleDemoMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = DemoPurple,
                        ),
                        modifier = Modifier.testTag("demo_mode_switch"),
                    )
                }
            }
        }

        // Quick Shortcut Card for ESP32 Arduino Code
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp))
                    .clickable { onOpenEsp32Code(activeDevice) }
                    .testTag("open_esp32_code_card"),
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurfaceElevated,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EmeraldDarkPill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperBoard,
                            contentDescription = "ESP32 controller setup",
                            tint = EmeraldBright,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ESP32 Setup & Arduino Code",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Includes offline auto-watering & daily backup schedule",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open code",
                        tint = EmeraldBright,
                    )
                }
            }
        }

        // SENSORS section header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SENSORS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = TextPrimary,
                )
                activeDevice?.let {
                    Text(
                        text = it.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        // 2-Column Sensor Cards: Soil Moisture (with Sparkline) + Air Temperature
        item {
            val moistureVal = activeDevice?.lastSoilMoisture?.toInt()
            val sensorOk = activeDevice?.lastSensorOk != false
            val startT = (activeDevice?.startThreshold ?: 35L).toInt()
            val stopT = (activeDevice?.stopThreshold ?: 65L).toInt()
            val moistureStatus = when {
                !sensorOk -> Triple("Sensor fault", CoralStop, CoralDeep)
                moistureVal == null -> Triple("No data", TextSecondary, Color(0xFF232D25))
                moistureVal <= VERY_DRY_SOIL_THRESHOLD -> Triple("Very dry", CoralStop, CoralDeep)
                moistureVal < startT -> Triple("Dry soil", AmberWarn, AmberDeep)
                moistureVal > stopT -> Triple("Wet soil", WaterBlue, WaterBlueDeep)
                else -> Triple("Optimal", EmeraldBright, EmeraldDarkPill)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Soil Moisture Card
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianSurfaceElevated,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "Soil\nMoisture",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextSecondary,
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EmeraldBright),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = "Soil moisture",
                                    tint = Color(0xFF06210F),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when {
                                !sensorOk -> "ERR"
                                moistureVal != null -> "$moistureVal%"
                                else -> "--"
                            },
                            style = MaterialTheme.typography.displayMedium,
                            color = if (!sensorOk) CoralStop else TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MiniSparkline(
                            values = recentDeviceMoisture,
                            lineColor = if (!sensorOk) CoralStop else WaterBlue,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusBadge(
                            label = moistureStatus.first,
                            dotColor = moistureStatus.second,
                            containerColor = moistureStatus.third,
                        )
                    }
                }

                // Right Stacked Cards: Temp + Humidity
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val tempVal = activeDevice?.lastTemperature
                    val humVal = activeDevice?.lastHumidity?.toInt()
                    SmallMetricCard(
                        title = "Air Temp",
                        value = if (tempVal != null) String.format(Locale.getDefault(), "%.1f°C", tempVal) else "--",
                        badgeLabel = if (tempVal != null && tempVal > 34) "Warm" else "Comfortable",
                        badgeColor = if (tempVal != null && tempVal > 34) AmberWarn else EmeraldBright,
                        badgeBg = if (tempVal != null && tempVal > 34) AmberDeep else EmeraldDarkPill,
                        icon = Icons.Rounded.Thermostat,
                        iconTint = AmberWarn,
                    )
                    SmallMetricCard(
                        title = "Humidity",
                        value = if (humVal != null) "$humVal%" else "--",
                        badgeLabel = if (humVal != null && humVal < 35) "Dry air" else "Balanced",
                        badgeColor = if (humVal != null && humVal < 35) AmberWarn else WaterBlue,
                        badgeBg = if (humVal != null && humVal < 35) AmberDeep else WaterBlueDeep,
                        icon = Icons.Rounded.Air,
                        iconTint = WaterBlue,
                    )
                }
            }
        }

        // Pump Status & Device Connection Cards
        item {
            val pumpOn = activeDevice?.lastPumpOn == true
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(
                            1.dp,
                            if (pumpOn) WaterBlue.copy(alpha = 0.6f) else ObsidianBorder,
                            RoundedCornerShape(22.dp),
                        )
                        .clickable { onOpenControl() }
                        .testTag("pump_status_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianSurfaceElevated,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Water pump status",
                            tint = if (pumpOn) WaterBlue else TextSecondary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Pump Status",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (pumpOn) "ON" else "OFF",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (pumpOn) WaterBlue else TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Mode: ${activeDevice?.mode?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Auto"} · Tap to change",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianSurfaceElevated,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = if (isOnline) "Online" else "Offline",
                            tint = if (isOnline) EmeraldBright else CoralStop,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Device Health",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (isOnline) "Online" else "Offline",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (isOnline) EmeraldBright else CoralStop,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last update: ${formatTimeShort(lastUpdatedMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SmallMetricCard(
    title: String,
    value: String,
    badgeLabel: String,
    badgeColor: Color,
    badgeBg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            StatusBadge(
                label = badgeLabel,
                dotColor = badgeColor,
                containerColor = badgeBg,
            )
        }
    }
}
