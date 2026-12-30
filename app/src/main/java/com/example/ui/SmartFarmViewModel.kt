package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Device
import com.example.data.DeviceReadingPayload
import com.example.data.FarmAlert
import com.example.data.FarmRepository
import com.example.data.Garden
import com.example.data.HistoryRange
import com.example.data.IrrigationMode
import com.example.data.SensorReading
import com.example.data.UiState
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SmartFarmViewModel(
    private val repository: FarmRepository,
    val currentUserId: String,
) : ViewModel() {

    val gardensState: StateFlow<UiState<List<Garden>>> = repository.observeGardens(currentUserId)
        .map<List<Garden>, UiState<List<Garden>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "Failed to load gardens") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val devicesState: StateFlow<UiState<List<Device>>> = repository.observeDevices(currentUserId)
        .map<List<Device>, UiState<List<Device>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "Failed to load devices") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val readingsState: StateFlow<UiState<List<SensorReading>>> = repository.observeReadings(currentUserId)
        .map<List<SensorReading>, UiState<List<SensorReading>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "Failed to load history") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val alertsState: StateFlow<UiState<List<FarmAlert>>> = repository.observeAlerts(currentUserId)
        .map<List<FarmAlert>, UiState<List<FarmAlert>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "Failed to load alerts") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedGardenId = MutableStateFlow<String?>(null)
    val selectedGardenId: StateFlow<String?> = _selectedGardenId.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow<String?>(null)
    val selectedDeviceId: StateFlow<String?> = _selectedDeviceId.asStateFlow()

    private val _selectedHistoryRange = MutableStateFlow(HistoryRange.HOURS_24)
    val selectedHistoryRange: StateFlow<HistoryRange> = _selectedHistoryRange.asStateFlow()

    private val _demoSimulatorRunning = MutableStateFlow(false)
    val demoSimulatorRunning: StateFlow<Boolean> = _demoSimulatorRunning.asStateFlow()

    private val _simulateSensorFault = MutableStateFlow(false)
    val simulateSensorFault: StateFlow<Boolean> = _simulateSensorFault.asStateFlow()

    private val _simulateDrySoil = MutableStateFlow(false)
    val simulateDrySoil: StateFlow<Boolean> = _simulateDrySoil.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var demoJob: Job? = null
    private val notifiedOfflineIds = mutableSetOf<String>()

    init {
        // Tick every 2s so "Offline after 30s" updates accurately on screen
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowEpochMs.value = now
                checkOfflineDevices(now)
                delay(2000L)
            }
        }
    }

    private suspend fun handleStreamError(
        error: Throwable,
        fallback: String,
        emitError: suspend (UiState.Error) -> Unit,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emitError(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error).ifBlank { fallback }))
    }

    private fun checkOfflineDevices(nowMs: Long) {
        val devices = (devicesState.value as? UiState.Success)?.data ?: return
        val alerts = (alertsState.value as? UiState.Success)?.data ?: emptyList()
        devices.forEach { device ->
            val hasSeenBefore = device.lastSeenAt != null
            val online = device.checkOnline(nowMs)
            if (hasSeenBefore && !online && notifiedOfflineIds.add(device.id)) {
                viewModelScope.launch {
                    repository.createOfflineAlertIfMissing(currentUserId, device, alerts)
                }
            } else if (online) {
                notifiedOfflineIds.remove(device.id)
            }
        }
    }

    fun selectGarden(gardenId: String) {
        _selectedGardenId.value = gardenId
        val devices = (devicesState.value as? UiState.Success)?.data ?: emptyList()
        devices.firstOrNull { it.gardenId == gardenId }?.let { _selectedDeviceId.value = it.id }
    }

    fun selectDevice(deviceId: String) {
        _selectedDeviceId.value = deviceId
        val devices = (devicesState.value as? UiState.Success)?.data ?: emptyList()
        devices.firstOrNull { it.id == deviceId }?.let { _selectedGardenId.value = it.gardenId }
    }

    fun selectHistoryRange(range: HistoryRange) {
        _selectedHistoryRange.value = range
    }

    fun toggleDemoFault(enabled: Boolean) {
        _simulateSensorFault.value = enabled
        _messages.tryEmit(if (enabled) "Demo: Sensor failure simulation ON" else "Demo: Sensor failure simulation OFF")
    }

    fun toggleDemoDrySoil(enabled: Boolean) {
        _simulateDrySoil.value = enabled
        _messages.tryEmit(if (enabled) "Demo: Very dry soil simulation ON" else "Demo: Normal soil moisture")
    }

    fun startOrStopDemoMode(enable: Boolean) {
        if (enable) {
            if (_demoSimulatorRunning.value) return
            viewModelScope.launch {
                var devices = (devicesState.value as? UiState.Success)?.data ?: emptyList()
                if (devices.isEmpty()) {
                    _isBusy.value = true
                    val seeded = repository.seedDemoGardenWithHistory(currentUserId)
                    _isBusy.value = false
                    if (seeded.isFailure) {
                        _messages.tryEmit(friendlyFirestoreMessage(seeded.exceptionOrNull()!!))
                        return@launch
                    }
                    _selectedGardenId.value = seeded.getOrNull()
                    _messages.tryEmit("Demo garden created. Simulated updates are running every 5s.")
                    delay(400L)
                    devices = (devicesState.value as? UiState.Success)?.data ?: emptyList()
                } else {
                    _messages.tryEmit("Demo mode ON — sending simulated readings every 5 seconds.")
                }
                _demoSimulatorRunning.value = true
                demoJob?.cancel()
                demoJob = viewModelScope.launch {
                    while (isActive && _demoSimulatorRunning.value) {
                        sendSingleDemoTick()
                        delay(5000L)
                    }
                }
            }
        } else {
            _demoSimulatorRunning.value = false
            demoJob?.cancel()
            demoJob = null
            _messages.tryEmit("Demo mode paused. Devices will show Offline after 30s without data.")
        }
    }

    fun sendDemoTickNow() {
        viewModelScope.launch {
            sendSingleDemoTick()
        }
    }

    private suspend fun sendSingleDemoTick() {
        val devices = (devicesState.value as? UiState.Success)?.data ?: return
        val targetDevice = devices.firstOrNull { it.id == _selectedDeviceId.value }
            ?: devices.firstOrNull()
            ?: return
        val alerts = (alertsState.value as? UiState.Success)?.data ?: emptyList()

        val sensorOk = !_simulateSensorFault.value
        val previousMoisture = (targetDevice.lastSoilMoisture ?: 52L).toInt()
        val previousTemp = targetDevice.lastTemperature ?: 26.2
        val previousHumidity = (targetDevice.lastHumidity ?: 60L).toInt()

        val nextPumpOn = when {
            targetDevice.parsedMode == IrrigationMode.MANUAL -> targetDevice.manualPumpOn
            !sensorOk -> false // Safe fallback waits for scheduled run
            targetDevice.lastPumpOn -> previousMoisture <= targetDevice.stopThreshold.toInt()
            else -> previousMoisture < targetDevice.startThreshold.toInt()
        }

        val nextMoisture = when {
            !sensorOk -> 0
            _simulateDrySoil.value -> Random.nextInt(10, 18)
            nextPumpOn -> (previousMoisture + Random.nextInt(3, 8)).coerceIn(0, 95)
            else -> (previousMoisture - Random.nextInt(1, 4)).coerceIn(15, 95)
        }
        val nextTemp = ((previousTemp + Random.nextDouble(-0.5, 0.5)).coerceIn(18.0, 39.0) * 10.0).roundToInt() / 10.0
        val nextHumidity = (previousHumidity + Random.nextInt(-2, 3)).coerceIn(32, 88)

        val result = repository.ingestDeviceReading(
            userId = currentUserId,
            payload = DeviceReadingPayload(
                deviceKey = targetDevice.deviceKey,
                soilMoisture = nextMoisture,
                temperature = nextTemp,
                humidity = nextHumidity,
                pumpOn = nextPumpOn,
                sensorOk = sensorOk,
                demoData = true,
            ),
            recentAlerts = alerts,
        )
        result.onFailure { err ->
            _messages.tryEmit(friendlyFirestoreMessage(err))
        }
    }

    fun seedDemoGarden() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedDemoGardenWithHistory(currentUserId)
            _isBusy.value = false
            result.onSuccess { gardenId ->
                _selectedGardenId.value = gardenId
                _messages.tryEmit("Demo garden added with 24h, 7d, and 30d history.")
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun addGarden(name: String, location: String, cropName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addGarden(currentUserId, name, location, cropName)
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedGardenId.value = id
                _messages.tryEmit("Garden added.")
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun renameGarden(gardenId: String, name: String, location: String, cropName: String) {
        viewModelScope.launch {
            val result = repository.renameGarden(currentUserId, gardenId, name, location, cropName)
            result.onSuccess { _messages.tryEmit("Garden updated.") }
                .onFailure { err -> _messages.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteGarden(gardenId: String) {
        viewModelScope.launch {
            val result = repository.deleteGarden(currentUserId, gardenId)
            result.onSuccess {
                if (_selectedGardenId.value == gardenId) _selectedGardenId.value = null
                _messages.tryEmit("Garden deleted.")
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun addDevice(gardenId: String, name: String, startThreshold: Int, stopThreshold: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addDevice(currentUserId, gardenId, name, startThreshold, stopThreshold)
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedDeviceId.value = id
                _messages.tryEmit("Device added with a new secret key.")
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun renameDevice(deviceId: String, newName: String) {
        viewModelScope.launch {
            val result = repository.renameDevice(currentUserId, deviceId, newName)
            result.onSuccess { _messages.tryEmit("Device renamed.") }
                .onFailure { err -> _messages.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun regenerateDeviceKey(deviceId: String) {
        viewModelScope.launch {
            val result = repository.regenerateDeviceKey(currentUserId, deviceId)
            result.onSuccess { _messages.tryEmit("Secret device key updated. Update your ESP32 sketch too.") }
                .onFailure { err -> _messages.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteDevice(deviceId: String) {
        viewModelScope.launch {
            val result = repository.deleteDevice(currentUserId, deviceId)
            result.onSuccess {
                if (_selectedDeviceId.value == deviceId) _selectedDeviceId.value = null
                _messages.tryEmit("Device deleted.")
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun updateIrrigation(
        deviceId: String,
        mode: IrrigationMode,
        manualPumpOn: Boolean,
        startThreshold: Int,
        stopThreshold: Int,
    ) {
        if (startThreshold >= stopThreshold) {
            _messages.tryEmit("Start watering % must be lower than stop watering %.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateIrrigationSettings(
                userId = currentUserId,
                deviceId = deviceId,
                mode = mode,
                manualPumpOn = manualPumpOn,
                startThreshold = startThreshold,
                stopThreshold = stopThreshold,
            )
            result.onSuccess {
                val label = when {
                    mode == IrrigationMode.AUTO -> "Saved: Automatic mode (${startThreshold}% → ${stopThreshold}%)"
                    manualPumpOn -> "Manual override: Pump turned ON"
                    else -> "Manual override: Pump STOPPED"
                }
                _messages.tryEmit(label)
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun acknowledgeAlert(alertId: String) {
        viewModelScope.launch {
            val result = repository.acknowledgeAlert(currentUserId, alertId)
            result.onFailure { err -> _messages.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            val result = repository.deleteAlert(currentUserId, alertId)
            result.onFailure { err -> _messages.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        demoJob?.cancel()
    }
}
