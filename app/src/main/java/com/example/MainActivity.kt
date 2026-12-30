package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.Device
import com.example.data.FarmRepository
import com.example.data.UiState
import com.example.ui.SmartFarmViewModel
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.Esp32CodeSheet
import com.example.ui.screens.GardensDevicesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.CoralStop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDarkPill
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SmartFarmTheme
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class FarmTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MONITOR("Monitor", Icons.Rounded.GridView, Icons.Outlined.GridView),
    CONTROL("Control", Icons.Rounded.Tune, Icons.Outlined.Tune),
    HISTORY("History", Icons.Rounded.ShowChart, Icons.Outlined.ShowChart),
    GARDENS("Gardens", Icons.Rounded.Eco, Icons.Outlined.Eco),
    ALERTS("Alerts", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            SmartFarmTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {},
                onUnauthenticated = {},
            )
        }
    }

    val user = currentUser
    if (user == null) {
        LoginScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: SmartFarmViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        SmartFarmViewModel(
                            repository = FarmRepository(db, auth),
                            currentUserId = user.uid,
                        )
                    }
                }
            )
            SmartFarmScaffold(
                viewModel = viewModel,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }
    }
}

@Composable
private fun SmartFarmScaffold(
    viewModel: SmartFarmViewModel,
    onSignOut: () -> Unit,
) {
    val gardensState by viewModel.gardensState.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val readingsState by viewModel.readingsState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()

    val selectedGardenId by viewModel.selectedGardenId.collectAsStateWithLifecycle()
    val selectedDeviceId by viewModel.selectedDeviceId.collectAsStateWithLifecycle()
    val selectedHistoryRange by viewModel.selectedHistoryRange.collectAsStateWithLifecycle()
    val demoSimulatorRunning by viewModel.demoSimulatorRunning.collectAsStateWithLifecycle()
    val simulateSensorFault by viewModel.simulateSensorFault.collectAsStateWithLifecycle()
    val simulateDrySoil by viewModel.simulateDrySoil.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(FarmTab.MONITOR) }
    var showEsp32Sheet by remember { mutableStateOf(false) }
    var esp32SheetDevice by remember { mutableStateOf<Device?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val unreadAlertCount = (alertsState as? UiState.Success)?.data?.count { !it.acknowledged } ?: 0

    BackHandler(enabled = currentTab != FarmTab.MONITOR) {
        currentTab = FarmTab.MONITOR
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp,
                    ) {
                        FarmTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unreadAlertCount = unreadAlertCount,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = EmeraldDarkPill,
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        FarmTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unreadAlertCount = unreadAlertCount,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = EmeraldDarkPill,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) {
                        when (currentTab) {
                            FarmTab.MONITOR -> DashboardScreen(
                                gardensState = gardensState,
                                devicesState = devicesState,
                                readingsState = readingsState,
                                selectedGardenId = selectedGardenId,
                                selectedDeviceId = selectedDeviceId,
                                unreadAlertCount = unreadAlertCount,
                                demoSimulatorRunning = demoSimulatorRunning,
                                nowEpochMs = nowEpochMs,
                                onSelectDevice = viewModel::selectDevice,
                                onToggleDemoMode = viewModel::startOrStopDemoMode,
                                onSeedDemoGarden = viewModel::seedDemoGarden,
                                onOpenAlerts = { currentTab = FarmTab.ALERTS },
                                onOpenGardens = { currentTab = FarmTab.GARDENS },
                                onOpenControl = { currentTab = FarmTab.CONTROL },
                                onOpenEsp32Code = { device ->
                                    esp32SheetDevice = device
                                    showEsp32Sheet = true
                                },
                                onSignOut = onSignOut,
                            )

                            FarmTab.CONTROL -> ControlScreen(
                                gardensState = gardensState,
                                devicesState = devicesState,
                                selectedDeviceId = selectedDeviceId,
                                nowEpochMs = nowEpochMs,
                                onSelectDevice = viewModel::selectDevice,
                                onUpdateIrrigation = viewModel::updateIrrigation,
                                onOpenGardens = { currentTab = FarmTab.GARDENS },
                                onStartDemoMode = { viewModel.startOrStopDemoMode(true) },
                            )

                            FarmTab.HISTORY -> HistoryScreen(
                                devicesState = devicesState,
                                readingsState = readingsState,
                                selectedDeviceId = selectedDeviceId,
                                selectedRange = selectedHistoryRange,
                                nowEpochMs = nowEpochMs,
                                onSelectRange = viewModel::selectHistoryRange,
                                onSelectDevice = viewModel::selectDevice,
                                onStartDemoMode = { viewModel.startOrStopDemoMode(true) },
                            )

                            FarmTab.GARDENS -> GardensDevicesScreen(
                                gardensState = gardensState,
                                devicesState = devicesState,
                                nowEpochMs = nowEpochMs,
                                onAddGarden = viewModel::addGarden,
                                onRenameGarden = viewModel::renameGarden,
                                onDeleteGarden = viewModel::deleteGarden,
                                onAddDevice = { gardenId, name -> viewModel.addDevice(gardenId, name, 35, 65) },
                                onRenameDevice = viewModel::renameDevice,
                                onRegenerateKey = viewModel::regenerateDeviceKey,
                                onDeleteDevice = viewModel::deleteDevice,
                                onSeedDemoGarden = viewModel::seedDemoGarden,
                                onOpenEsp32Code = { device ->
                                    esp32SheetDevice = device
                                    showEsp32Sheet = true
                                },
                            )

                            FarmTab.ALERTS -> AlertsScreen(
                                alertsState = alertsState,
                                demoSimulatorRunning = demoSimulatorRunning,
                                simulateSensorFault = simulateSensorFault,
                                simulateDrySoil = simulateDrySoil,
                                onToggleDemoFault = viewModel::toggleDemoFault,
                                onToggleDemoDrySoil = viewModel::toggleDemoDrySoil,
                                onAcknowledge = viewModel::acknowledgeAlert,
                                onDelete = viewModel::deleteAlert,
                            )
                        }
                    }
                }
            }
        }

        if (showEsp32Sheet) {
            Esp32CodeSheet(
                device = esp32SheetDevice,
                onDismiss = { showEsp32Sheet = false },
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: FarmTab,
    selected: Boolean,
    unreadAlertCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == FarmTab.ALERTS && unreadAlertCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = CoralStop, contentColor = Color.White) {
                    Text(unreadAlertCount.coerceAtMost(9).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
