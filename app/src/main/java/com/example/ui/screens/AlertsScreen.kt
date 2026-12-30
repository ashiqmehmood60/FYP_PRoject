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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.AlertType
import com.example.data.FarmAlert
import com.example.data.UiState
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.formatDateTimeTable
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralStop
import com.example.ui.theme.DemoPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AlertsScreen(
    alertsState: UiState<List<FarmAlert>>,
    demoSimulatorRunning: Boolean,
    simulateSensorFault: Boolean,
    simulateDrySoil: Boolean,
    onToggleDemoFault: (Boolean) -> Unit,
    onToggleDemoDrySoil: (Boolean) -> Unit,
    onAcknowledge: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var showActiveOnly by remember { mutableStateOf(true) }
    val allAlerts = (alertsState as? UiState.Success)?.data ?: emptyList()
    val visibleAlerts = if (showActiveOnly) allAlerts.filter { !it.acknowledged } else allAlerts

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Alerts",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Warnings for very dry soil, offline devices, and sensor faults.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showActiveOnly,
                        onClick = { showActiveOnly = true },
                        label = { Text("Active (${allAlerts.count { !it.acknowledged }})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkPill,
                            selectedLabelColor = EmeraldBright,
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag("alerts_filter_active"),
                    )
                    FilterChip(
                        selected = !showActiveOnly,
                        onClick = { showActiveOnly = false },
                        label = { Text("All (${allAlerts.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkPill,
                            selectedLabelColor = EmeraldBright,
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag("alerts_filter_all"),
                    )
                }
            }
        }

        // Demo Alert Test Controls (only visible when Demo Mode is ON)
        if (demoSimulatorRunning) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DemoPurple.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurfaceElevated,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Science, contentDescription = null, tint = DemoPurple, modifier = Modifier.size(20.dp))
                            Text("Test Alerts in Demo Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Simulate very dry soil (<20%)", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Switch(
                                checked = simulateDrySoil,
                                onCheckedChange = onToggleDemoDrySoil,
                                colors = SwitchDefaults.colors(checkedTrackColor = CoralStop),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Simulate soil sensor failure", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Switch(
                                checked = simulateSensorFault,
                                onCheckedChange = onToggleDemoFault,
                                colors = SwitchDefaults.colors(checkedTrackColor = AmberWarn),
                            )
                        }
                    }
                }
            }
        }

        if (alertsState is UiState.Loading) {
            item { LoadingStateCard("Checking for alerts…") }
            return@LazyColumn
        }
        if (alertsState is UiState.Error) {
            item { ErrorStateCard(alertsState.message) }
        }
        if (visibleAlerts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (showActiveOnly) "All clear!" else "No alerts yet",
                    message = "Your soil, sensors, and devices look healthy. You will see warnings here if soil gets very dry, a device goes offline, or a sensor fails.",
                    icon = Icons.Outlined.CheckCircle,
                )
            }
            return@LazyColumn
        }

        items(visibleAlerts, key = { it.id }) { alert ->
            AlertItemCard(
                alert = alert,
                onAcknowledge = { onAcknowledge(alert.id) },
                onDelete = { onDelete(alert.id) },
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AlertItemCard(
    alert: FarmAlert,
    onAcknowledge: () -> Unit,
    onDelete: () -> Unit,
) {
    val isCritical = alert.parsedSeverity == AlertSeverity.CRITICAL
    val accent = if (isCritical) CoralStop else AmberWarn
    val badgeBg = if (isCritical) CoralDeep else AmberDeep
    val icon = when (alert.parsedType) {
        AlertType.DRY_SOIL -> Icons.Rounded.WaterDrop
        AlertType.OFFLINE -> Icons.Rounded.WifiOff
        AlertType.SENSOR_FAILURE -> Icons.Rounded.ErrorOutline
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (alert.acknowledged) ObsidianBorder else accent.copy(alpha = 0.55f),
                RoundedCornerShape(22.dp),
            ),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = alert.title, tint = accent, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatDateTimeTable(alert.createdAt?.toDate()?.time),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        if (alert.demoData) DemoDataBadge()
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete alert", tint = TextSecondary)
                }
            }
            if (!alert.acknowledged) {
                OutlinedButton(
                    onClick = onAcknowledge,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ack_alert_${alert.id}"),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mark as Seen", color = EmeraldBright)
                }
            }
        }
    }
}
