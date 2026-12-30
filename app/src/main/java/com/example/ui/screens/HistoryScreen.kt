package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Device
import com.example.data.HistoryRange
import com.example.data.SensorReading
import com.example.data.UiState
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.SensorLineChart
import com.example.ui.components.formatDateTimeTable
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralStop
import com.example.ui.theme.DemoPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WaterBlue
import java.util.Locale

@Composable
fun HistoryScreen(
    devicesState: UiState<List<Device>>,
    readingsState: UiState<List<SensorReading>>,
    selectedDeviceId: String?,
    selectedRange: HistoryRange,
    nowEpochMs: Long,
    onSelectRange: (HistoryRange) -> Unit,
    onSelectDevice: (String) -> Unit,
    onStartDemoMode: () -> Unit,
) {
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val allReadings = (readingsState as? UiState.Success)?.data ?: emptyList()
    val activeDevice = devices.firstOrNull { it.id == selectedDeviceId } ?: devices.firstOrNull()

    val cutoffMs = nowEpochMs - selectedRange.durationMs
    val filteredDescending = allReadings.filter { reading ->
        val ts = reading.recordedAt?.toDate()?.time ?: 0L
        val matchesDevice = activeDevice == null || reading.deviceId == activeDevice.id
        matchesDevice && ts >= cutoffMs
    }
    val chartAscending = filteredDescending.reversed()
    val containsDemoData = filteredDescending.any { it.demoData }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Track moisture, warmth, and humidity over time",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                }
                if (containsDemoData) {
                    DemoDataBadge()
                }
            }
        }

        // Range Chips: 24 hours / 7 days / 30 days
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryRange.entries.forEach { range ->
                    val selected = range == selectedRange
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRange(range) },
                        label = {
                            Text(
                                text = range.label,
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
                        modifier = Modifier.testTag("history_range_${range.name.lowercase()}"),
                    )
                }
            }
        }

        // Optional device switcher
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
                            label = { Text(device.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldBright,
                                selectedLabelColor = ObsidianBackground,
                                containerColor = ObsidianSurfaceElevated,
                                labelColor = TextSecondary,
                            ),
                        )
                    }
                }
            }
        }

        if (readingsState is UiState.Loading) {
            item { LoadingStateCard("Loading reading history…") }
            return@LazyColumn
        }
        if (readingsState is UiState.Error) {
            item { ErrorStateCard(readingsState.message) }
        }
        if (filteredDescending.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No readings for ${selectedRange.label}",
                    message = "Connect your ESP32 controller or turn on Demo mode to fill charts with clearly labeled simulated readings.",
                    icon = Icons.Rounded.ShowChart,
                    secondaryActionLabel = "Start Demo Mode",
                    onSecondaryAction = onStartDemoMode,
                )
            }
            return@LazyColumn
        }

        // Line Charts
        item {
            SensorLineChart(
                title = "Soil Moisture",
                unit = "%",
                values = chartAscending.filter { it.sensorOk }.map { it.soilMoisture.toFloat() },
                minBound = 0f,
                maxBound = 100f,
                lineColor = EmeraldBright,
                startThresholdLine = activeDevice?.startThreshold?.toFloat(),
                stopThresholdLine = activeDevice?.stopThreshold?.toFloat(),
            )
        }
        item {
            SensorLineChart(
                title = "Air Temperature",
                unit = "°C",
                values = chartAscending.map { it.temperature.toFloat() },
                minBound = 0f,
                maxBound = 50f,
                lineColor = AmberWarn,
            )
        }
        item {
            SensorLineChart(
                title = "Air Humidity",
                unit = "%",
                values = chartAscending.map { it.humidity.toFloat() },
                minBound = 0f,
                maxBound = 100f,
                lineColor = WaterBlue,
            )
        }

        // Readings Table Header
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "READINGS TABLE (${filteredDescending.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = EmeraldDarkPill,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Time", style = MaterialTheme.typography.labelMedium, color = EmeraldBright, modifier = Modifier.weight(1.3f))
                    Text("Soil", style = MaterialTheme.typography.labelMedium, color = EmeraldBright, modifier = Modifier.weight(0.7f))
                    Text("Temp", style = MaterialTheme.typography.labelMedium, color = EmeraldBright, modifier = Modifier.weight(0.75f))
                    Text("Hum", style = MaterialTheme.typography.labelMedium, color = EmeraldBright, modifier = Modifier.weight(0.65f))
                    Text("Pump", style = MaterialTheme.typography.labelMedium, color = EmeraldBright, modifier = Modifier.weight(0.65f))
                }
            }
        }

        items(filteredDescending.take(60), key = { it.id }) { reading ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurfaceElevated)
                    .border(1.dp, ObsidianBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1.3f)) {
                    Text(
                        text = formatDateTimeTable(reading.recordedAt?.toDate()?.time),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                    if (reading.demoData) {
                        Text(
                            text = "Demo",
                            style = MaterialTheme.typography.labelSmall,
                            color = DemoPurple,
                        )
                    }
                }
                Text(
                    text = if (reading.sensorOk) "${reading.soilMoisture}%" else "ERR",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (reading.sensorOk) EmeraldBright else CoralStop,
                    modifier = Modifier.weight(0.7f),
                )
                Text(
                    text = String.format(Locale.getDefault(), "%.1f°", reading.temperature),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(0.75f),
                )
                Text(
                    text = "${reading.humidity}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WaterBlue,
                    modifier = Modifier.weight(0.65f),
                )
                Text(
                    text = if (reading.pumpOn) "ON" else "OFF",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (reading.pumpOn) WaterBlue else TextSecondary,
                    modifier = Modifier.weight(0.65f),
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
