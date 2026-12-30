package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Device
import com.example.data.Garden
import com.example.data.UiState
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralStop
import com.example.ui.theme.DemoDeep
import com.example.ui.theme.DemoPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GardensDevicesScreen(
    gardensState: UiState<List<Garden>>,
    devicesState: UiState<List<Device>>,
    nowEpochMs: Long,
    onAddGarden: (name: String, location: String, crop: String) -> Unit,
    onRenameGarden: (id: String, name: String, location: String, crop: String) -> Unit,
    onDeleteGarden: (id: String) -> Unit,
    onAddDevice: (gardenId: String, name: String) -> Unit,
    onRenameDevice: (id: String, name: String) -> Unit,
    onRegenerateKey: (id: String) -> Unit,
    onDeleteDevice: (id: String) -> Unit,
    onSeedDemoGarden: () -> Unit,
    onOpenEsp32Code: (Device) -> Unit,
) {
    val context = LocalContext.current
    val gardens = (gardensState as? UiState.Success)?.data ?: emptyList()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()

    var showAddGardenDialog by remember { mutableStateOf(false) }
    var editingGarden by remember { mutableStateOf<Garden?>(null) }
    var deletingGarden by remember { mutableStateOf<Garden?>(null) }

    var addDeviceForGarden by remember { mutableStateOf<Garden?>(null) }
    var editingDevice by remember { mutableStateOf<Device?>(null) }
    var deletingDevice by remember { mutableStateOf<Device?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Gardens & Devices",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Add gardens, rename plots, and manage secret ESP32 device keys.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showAddGardenDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBright,
                            contentColor = Color(0xFF06210F),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("add_garden_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Garden", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = onSeedDemoGarden,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DemoDeep,
                            contentColor = DemoPurple,
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("seed_demo_garden_button"),
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Demo Plot", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        if (gardensState is UiState.Loading || devicesState is UiState.Loading) {
            item { LoadingStateCard("Loading gardens and devices…") }
            return@LazyColumn
        }
        if (gardensState is UiState.Error) {
            item { ErrorStateCard(gardensState.message) }
        }
        if (gardens.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No gardens yet",
                    message = "Create your first garden above or tap Demo Plot to try the app with simulated readings and charts.",
                    icon = Icons.Outlined.Eco,
                    primaryActionLabel = "Add First Garden",
                    onPrimaryAction = { showAddGardenDialog = true },
                    secondaryActionLabel = "Create Demo Plot",
                    onSecondaryAction = onSeedDemoGarden,
                )
            }
            return@LazyColumn
        }

        items(gardens, key = { it.id }) { garden ->
            val gardenDevices = devices.filter { it.gardenId == garden.id }
            GardenCard(
                garden = garden,
                devices = gardenDevices,
                nowEpochMs = nowEpochMs,
                onRenameGarden = { editingGarden = garden },
                onDeleteGarden = { deletingGarden = garden },
                onAddDevice = { addDeviceForGarden = garden },
                onRenameDevice = { editingDevice = it },
                onRegenerateKey = { onRegenerateKey(it.id) },
                onDeleteDevice = { deletingDevice = it },
                onCopyKey = { key ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Device Key", key))
                    Toast.makeText(context, "Secret device key copied", Toast.LENGTH_SHORT).show()
                },
                onOpenEsp32Code = onOpenEsp32Code,
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddGardenDialog) {
        GardenFormDialog(
            title = "Add Garden",
            confirmLabel = "Add",
            initialName = "",
            initialLocation = "",
            initialCrop = "",
            onDismiss = { showAddGardenDialog = false },
            onConfirm = { n, l, c ->
                onAddGarden(n, l, c)
                showAddGardenDialog = false
            },
        )
    }

    editingGarden?.let { garden ->
        GardenFormDialog(
            title = "Rename Garden",
            confirmLabel = "Save",
            initialName = garden.name,
            initialLocation = garden.location,
            initialCrop = garden.cropName,
            onDismiss = { editingGarden = null },
            onConfirm = { n, l, c ->
                onRenameGarden(garden.id, n, l, c)
                editingGarden = null
            },
        )
    }

    deletingGarden?.let { garden ->
        AlertDialog(
            onDismissRequest = { deletingGarden = null },
            containerColor = ObsidianSurfaceElevated,
            title = { Text("Delete \"${garden.name}\"?", color = TextPrimary) },
            text = { Text("This removes the garden, its devices, and recent readings.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGarden(garden.id)
                        deletingGarden = null
                    },
                    modifier = Modifier.testTag("confirm_delete_garden"),
                ) { Text("Delete", color = CoralStop) }
            },
            dismissButton = {
                TextButton(onClick = { deletingGarden = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    addDeviceForGarden?.let { garden ->
        DeviceNameDialog(
            title = "Add Device to ${garden.name}",
            confirmLabel = "Create",
            initialName = "",
            onDismiss = { addDeviceForGarden = null },
            onConfirm = { name ->
                onAddDevice(garden.id, name)
                addDeviceForGarden = null
            },
        )
    }

    editingDevice?.let { device ->
        DeviceNameDialog(
            title = "Rename Device",
            confirmLabel = "Save",
            initialName = device.name,
            onDismiss = { editingDevice = null },
            onConfirm = { name ->
                onRenameDevice(device.id, name)
                editingDevice = null
            },
        )
    }

    deletingDevice?.let { device ->
        AlertDialog(
            onDismissRequest = { deletingDevice = null },
            containerColor = ObsidianSurfaceElevated,
            title = { Text("Delete \"${device.name}\"?", color = TextPrimary) },
            text = { Text("Its secret device key will stop working right away.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDevice(device.id)
                        deletingDevice = null
                    },
                ) { Text("Delete", color = CoralStop) }
            },
            dismissButton = {
                TextButton(onClick = { deletingDevice = null }) { Text("Cancel", color = TextSecondary) }
            },
        )
    }
}

@Composable
private fun GardenCard(
    garden: Garden,
    devices: List<Device>,
    nowEpochMs: Long,
    onRenameGarden: () -> Unit,
    onDeleteGarden: () -> Unit,
    onAddDevice: () -> Unit,
    onRenameDevice: (Device) -> Unit,
    onRegenerateKey: (Device) -> Unit,
    onDeleteDevice: (Device) -> Unit,
    onCopyKey: (String) -> Unit,
    onOpenEsp32Code: (Device) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceElevated,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(EmeraldDarkPill),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Eco, contentDescription = null, tint = EmeraldBright)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = garden.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    val meta = listOf(garden.cropName, garden.location).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(text = meta, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                IconButton(onClick = onRenameGarden, modifier = Modifier.testTag("rename_garden_${garden.id}")) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename garden", tint = TextSecondary)
                }
                IconButton(onClick = onDeleteGarden, modifier = Modifier.testTag("delete_garden_${garden.id}")) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete garden", tint = CoralStop)
                }
            }

            if (devices.isEmpty()) {
                Text(
                    text = "No ESP32 controllers added yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            } else {
                devices.forEach { device ->
                    DeviceItemRow(
                        device = device,
                        isOnline = device.checkOnline(nowEpochMs),
                        onRename = { onRenameDevice(device) },
                        onRegenerateKey = { onRegenerateKey(device) },
                        onDelete = { onDeleteDevice(device) },
                        onCopyKey = { onCopyKey(device.deviceKey) },
                        onOpenCode = { onOpenEsp32Code(device) },
                    )
                }
            }

            OutlinedButton(
                onClick = onAddDevice,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_device_${garden.id}"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add ESP32 Device", color = EmeraldBright)
            }
        }
    }
}

@Composable
private fun DeviceItemRow(
    device: Device,
    isOnline: Boolean,
    onRename: () -> Unit,
    onRegenerateKey: () -> Unit,
    onDelete: () -> Unit,
    onCopyKey: () -> Unit,
    onOpenCode: () -> Unit,
) {
    var revealKey by remember { mutableStateOf(false) }
    val maskedKey = if (revealKey) device.deviceKey else "sf_••••••••••••••••"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBackground)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        label = if (isOnline) "Online" else "Offline",
                        dotColor = if (isOnline) EmeraldBright else CoralStop,
                        containerColor = if (isOnline) EmeraldDarkPill else CoralDeep,
                    )
                    if (device.demoMode) {
                        DemoDataBadge()
                    }
                }
            }
            Row {
                IconButton(onClick = onRename) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename device", tint = TextSecondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete device", tint = CoralStop)
                }
            }
        }

        // Secret device key row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurfaceElevated)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Key, contentDescription = "Secret key", tint = EmeraldBright, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = maskedKey,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { revealKey = !revealKey }) {
                Icon(
                    imageVector = if (revealKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (revealKey) "Hide key" else "Show key",
                    tint = TextSecondary,
                )
            }
            IconButton(onClick = onCopyKey) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy key", tint = EmeraldBright)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onOpenCode,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.DeveloperBoard, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ESP32 Code", color = EmeraldBright)
            }
            OutlinedButton(
                onClick = onRegenerateKey,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "New key", tint = TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Key", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun GardenFormDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialLocation: String,
    initialCrop: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, location: String, crop: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var location by remember { mutableStateOf(initialLocation) }
    var crop by remember { mutableStateOf(initialCrop) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceElevated,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Garden name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = crop,
                    onValueChange = { crop = it.take(60) },
                    label = { Text("Crop (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(80) },
                    label = { Text("Location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), location.trim(), crop.trim()) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = Color(0xFF06210F)),
                modifier = Modifier.testTag("dialog_confirm_garden"),
            ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}

@Composable
private fun DeviceNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceElevated,
        title = { Text(title, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Device name") },
                placeholder = { Text("e.g. Zone 1 Pump") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = Color(0xFF06210F)),
            ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
