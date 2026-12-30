package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.security.SecureRandom
import java.util.Date
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FarmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val secureRandom = SecureRandom()

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before saving changes.")
        check(uid == expectedUserId) { "Signed-in account changed. Please reopen the screen." }
        return uid
    }

    private fun userDoc(userId: String) = db.collection("users").document(userId)

    fun generateSecretDeviceKey(): String {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val sb = StringBuilder("sf_")
        repeat(20) {
            sb.append(chars[secureRandom.nextInt(chars.length)])
        }
        return sb.toString()
    }

    // ---- Realtime Streams ----

    fun observeGardens(userId: String): Flow<List<Garden>> {
        val path = "users/$userId/gardens"
        return userDoc(userId).collection("gardens")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Garden::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeDevices(userId: String): Flow<List<Device>> {
        val path = "users/$userId/devices"
        return userDoc(userId).collection("devices")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Device::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeReadings(userId: String, limit: Long = 240L): Flow<List<SensorReading>> {
        val path = "users/$userId/readings"
        return userDoc(userId).collection("readings")
            .orderBy("recordedAt", Query.Direction.DESCENDING)
            .limit(limit)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SensorReading::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeAlerts(userId: String): Flow<List<FarmAlert>> {
        val path = "users/$userId/alerts"
        return userDoc(userId).collection("alerts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100L)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FarmAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        userId: String,
        operation: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        if (auth.currentUser?.uid == userId) {
            handleFirestoreError(firestoreError ?: error, operation, path)
        }
    }

    // ---- Garden CRUD ----

    suspend fun addGarden(
        userId: String,
        name: String,
        location: String = "",
        cropName: String = "",
    ): Result<String> {
        var docPath = "users/$userId/gardens"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Garden name must be between 1 and 60 characters." }
            val cleanLocation = location.trim().take(80)
            val cleanCrop = cropName.trim().take(60)
            val ref = userDoc(uid).collection("gardens").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "location" to cleanLocation,
                "cropName" to cleanCrop,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameGarden(
        userId: String,
        gardenId: String,
        name: String,
        location: String = "",
        cropName: String = "",
    ): Result<Unit> {
        var docPath = "users/$userId/gardens/$gardenId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Garden name must be between 1 and 60 characters." }
            require(gardenId.isNotBlank()) { "Garden ID is missing." }
            val ref = userDoc(uid).collection("gardens").document(gardenId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "location" to location.trim().take(80),
                    "cropName" to cropName.trim().take(60),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGarden(userId: String, gardenId: String): Result<Unit> {
        var docPath = "users/$userId/gardens/$gardenId"
        return try {
            val uid = requireUserId(userId)
            // Delete child devices, readings, and alerts for this garden cleanly
            val devicesSnap = userDoc(uid).collection("devices")
                .whereEqualTo("gardenId", gardenId).get().await()
            val readingsSnap = userDoc(uid).collection("readings")
                .whereEqualTo("gardenId", gardenId).get().await()
            val alertsSnap = userDoc(uid).collection("alerts")
                .whereEqualTo("gardenId", gardenId).get().await()

            val batch = db.batch()
            devicesSnap.documents.forEach { batch.delete(it.reference) }
            readingsSnap.documents.take(200).forEach { batch.delete(it.reference) }
            alertsSnap.documents.take(100).forEach { batch.delete(it.reference) }
            batch.delete(userDoc(uid).collection("gardens").document(gardenId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Device CRUD & Secret Key ----

    suspend fun addDevice(
        userId: String,
        gardenId: String,
        name: String,
        startThreshold: Int = 35,
        stopThreshold: Int = 65,
        demoMode: Boolean = false,
    ): Result<String> {
        var docPath = "users/$userId/devices"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Device name must be between 1 and 60 characters." }
            require(gardenId.isNotBlank()) { "Please pick a garden first." }
            require(startThreshold in 5..90 && stopThreshold in 10..95 && startThreshold < stopThreshold) {
                "Start watering % must be less than stop watering %."
            }
            val ref = userDoc(uid).collection("devices").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "gardenId" to gardenId,
                "name" to cleanName,
                "deviceKey" to generateSecretDeviceKey(),
                "mode" to IrrigationMode.AUTO.name,
                "manualPumpOn" to false,
                "startThreshold" to startThreshold.toLong(),
                "stopThreshold" to stopThreshold.toLong(),
                "lastPumpOn" to false,
                "lastSensorOk" to true,
                "demoMode" to demoMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameDevice(userId: String, deviceId: String, newName: String): Result<Unit> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = newName.trim()
            require(cleanName.length in 1..60) { "Device name must be between 1 and 60 characters." }
            val ref = userDoc(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun regenerateDeviceKey(userId: String, deviceId: String): Result<String> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId(userId)
            val newKey = generateSecretDeviceKey()
            val ref = userDoc(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "deviceKey" to newKey,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(newKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(userId: String, deviceId: String): Result<Unit> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Irrigation Control ----

    suspend fun updateIrrigationSettings(
        userId: String,
        deviceId: String,
        mode: IrrigationMode,
        manualPumpOn: Boolean,
        startThreshold: Int,
        stopThreshold: Int,
    ): Result<Unit> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId(userId)
            require(startThreshold in 5..90) { "Start watering % must be between 5% and 90%." }
            require(stopThreshold in 10..95) { "Stop watering % must be between 10% and 95%." }
            require(startThreshold < stopThreshold) { "Start watering % must be less than stop watering %." }
            val ref = userDoc(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "mode" to mode.name,
                    "manualPumpOn" to manualPumpOn,
                    "startThreshold" to startThreshold.toLong(),
                    "stopThreshold" to stopThreshold.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ---- Shared Device Ingestion Logic (mirrors POST /api/device/readings) ----

    suspend fun ingestDeviceReading(
        userId: String,
        payload: DeviceReadingPayload,
        recentAlerts: List<FarmAlert> = emptyList(),
    ): Result<DeviceCommandResponse> {
        var docPath = "users/$userId/devices"
        return try {
            val uid = requireUserId(userId)
            require(payload.deviceKey.isNotBlank()) { "Missing secret device key." }

            val devicesSnap = userDoc(uid).collection("devices")
                .whereEqualTo("deviceKey", payload.deviceKey)
                .limit(1)
                .get()
                .await()

            val deviceDoc = devicesSnap.documents.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("Device key not recognized."))

            val device = deviceDoc.toObject(Device::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read device settings."))

            val safeMoisture = payload.soilMoisture.coerceIn(0, 100)
            val safeTemp = ((payload.temperature.coerceIn(-20.0, 70.0)) * 10.0).roundToInt() / 10.0
            val safeHumidity = payload.humidity.coerceIn(0, 100)

            val readingRef = userDoc(uid).collection("readings").document()
            docPath = readingRef.path

            val batch = db.batch()
            batch.set(
                readingRef,
                mapOf(
                    "userId" to uid,
                    "deviceId" to deviceDoc.id,
                    "gardenId" to device.gardenId,
                    "soilMoisture" to safeMoisture.toLong(),
                    "temperature" to safeTemp,
                    "humidity" to safeHumidity.toLong(),
                    "pumpOn" to payload.pumpOn,
                    "sensorOk" to payload.sensorOk,
                    "demoData" to payload.demoData,
                    "recordedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                deviceDoc.reference,
                mapOf(
                    "lastSoilMoisture" to safeMoisture.toLong(),
                    "lastTemperature" to safeTemp,
                    "lastHumidity" to safeHumidity.toLong(),
                    "lastPumpOn" to payload.pumpOn,
                    "lastSensorOk" to payload.sensorOk,
                    "demoMode" to payload.demoData,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            // Create plain-language alerts (avoiding spam duplicates of unacknowledged alerts)
            val activeForDevice = recentAlerts.filter { it.deviceId == deviceDoc.id && !it.acknowledged }
            if (!payload.sensorOk && activeForDevice.none { it.parsedType == AlertType.SENSOR_FAILURE }) {
                createAlertInternal(
                    userId = uid,
                    deviceId = deviceDoc.id,
                    gardenId = device.gardenId,
                    type = AlertType.SENSOR_FAILURE,
                    title = "Soil sensor not working",
                    message = "${device.name} switched to the safe daily watering backup schedule (max 90s per run).",
                    severity = AlertSeverity.CRITICAL,
                    demoData = payload.demoData,
                )
            } else if (payload.sensorOk && safeMoisture <= VERY_DRY_SOIL_THRESHOLD &&
                activeForDevice.none { it.parsedType == AlertType.DRY_SOIL }
            ) {
                createAlertInternal(
                    userId = uid,
                    deviceId = deviceDoc.id,
                    gardenId = device.gardenId,
                    type = AlertType.DRY_SOIL,
                    title = "Very dry soil (${safeMoisture}%)",
                    message = "${device.name} needs water urgently. Check the pump or water tank.",
                    severity = AlertSeverity.CRITICAL,
                    demoData = payload.demoData,
                )
            }

            Result.success(
                DeviceCommandResponse(
                    mode = device.parsedMode,
                    manualPumpOn = device.manualPumpOn,
                    startThreshold = device.startThreshold.toInt(),
                    stopThreshold = device.stopThreshold.toInt(),
                    serverMessage = "Reading saved",
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ---- Alerts ----

    suspend fun createOfflineAlertIfMissing(
        userId: String,
        device: Device,
        existingAlerts: List<FarmAlert>,
    ): Result<Unit> {
        val alreadyOpen = existingAlerts.any {
            it.deviceId == device.id && !it.acknowledged && it.parsedType == AlertType.OFFLINE
        }
        if (alreadyOpen) return Result.success(Unit)
        return createAlertInternal(
            userId = userId,
            deviceId = device.id,
            gardenId = device.gardenId,
            type = AlertType.OFFLINE,
            title = "Device offline",
            message = "${device.name} has not sent an update for over 30 seconds. Automatic watering keeps running locally.",
            severity = AlertSeverity.WARNING,
            demoData = device.demoMode,
        )
    }

    private suspend fun createAlertInternal(
        userId: String,
        deviceId: String,
        gardenId: String,
        type: AlertType,
        title: String,
        message: String,
        severity: AlertSeverity,
        demoData: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId/alerts"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("alerts").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "deviceId" to deviceId,
                    "gardenId" to gardenId,
                    "type" to type.name,
                    "title" to title.take(80),
                    "message" to message.take(240),
                    "severity" to severity.name,
                    "demoData" to demoData,
                    "acknowledged" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(userId: String, alertId: String): Result<Unit> {
        var docPath = "users/$userId/alerts/$alertId"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("alerts").document(alertId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "acknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(userId: String, alertId: String): Result<Unit> {
        var docPath = "users/$userId/alerts/$alertId"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("alerts").document(alertId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Demo Mode Seeding (clearly labeled demoData = true) ----

    suspend fun seedDemoGardenWithHistory(userId: String): Result<String> {
        var docPath = "users/$userId/gardens"
        return try {
            val uid = requireUserId(userId)
            val gardenRef = userDoc(uid).collection("gardens").document()
            docPath = gardenRef.path

            val dev1Ref = userDoc(uid).collection("devices").document()
            val dev2Ref = userDoc(uid).collection("devices").document()

            val batch = db.batch()
            batch.set(
                gardenRef,
                mapOf(
                    "userId" to uid,
                    "name" to "Demo Garden (alpha-1)",
                    "location" to "Simulated plot",
                    "cropName" to "Coriander",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                dev1Ref,
                mapOf(
                    "userId" to uid,
                    "gardenId" to gardenRef.id,
                    "name" to "Zone 1 Moisture Pump",
                    "deviceKey" to generateSecretDeviceKey(),
                    "mode" to IrrigationMode.AUTO.name,
                    "manualPumpOn" to false,
                    "startThreshold" to 35L,
                    "stopThreshold" to 70L,
                    "lastSoilMoisture" to 58L,
                    "lastTemperature" to 26.4,
                    "lastHumidity" to 62L,
                    "lastPumpOn" to false,
                    "lastSensorOk" to true,
                    "demoMode" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                dev2Ref,
                mapOf(
                    "userId" to uid,
                    "gardenId" to gardenRef.id,
                    "name" to "Zone 2 Herb Bed",
                    "deviceKey" to generateSecretDeviceKey(),
                    "mode" to IrrigationMode.AUTO.name,
                    "manualPumpOn" to false,
                    "startThreshold" to 40L,
                    "stopThreshold" to 75L,
                    "lastSoilMoisture" to 46L,
                    "lastTemperature" to 27.1,
                    "lastHumidity" to 59L,
                    "lastPumpOn" to false,
                    "lastSensorOk" to true,
                    "demoMode" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Seed 36 clearly marked Demo Mode readings spanning 30 days (dense in last 24h)
            val nowMs = System.currentTimeMillis()
            val offsetsMs = buildList {
                // Last 24h: 18 points every ~80 minutes
                for (i in 18 downTo 1) add(i * 80L * 60L * 1000L)
                // 7 days: 10 points
                for (i in 7 downTo 2) add(i * 24L * 60L * 60L * 1000L)
                // 30 days: 8 points
                for (d in listOf(28L, 24L, 20L, 17L, 14L, 11L, 9L, 8L)) add(d * 24L * 60L * 60L * 1000L)
            }
            offsetsMs.forEachIndexed { idx, offset ->
                val wave = sin(idx * 0.7)
                val moisture = (52 + (wave * 24)).roundToInt().coerceIn(22, 85)
                val temp = ((25.5 + sin(idx * 0.45) * 4.5) * 10.0).roundToInt() / 10.0
                val humidity = (60 + (sin(idx * 0.55) * 14)).roundToInt().coerceIn(38, 86)
                val pumpOn = moisture < 36
                val readingRef = userDoc(uid).collection("readings").document()
                batch.set(
                    readingRef,
                    mapOf(
                        "userId" to uid,
                        "deviceId" to dev1Ref.id,
                        "gardenId" to gardenRef.id,
                        "soilMoisture" to moisture.toLong(),
                        "temperature" to temp,
                        "humidity" to humidity.toLong(),
                        "pumpOn" to pumpOn,
                        "sensorOk" to true,
                        "demoData" to true,
                        "recordedAt" to Timestamp(Date(nowMs - offset)),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(gardenRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
