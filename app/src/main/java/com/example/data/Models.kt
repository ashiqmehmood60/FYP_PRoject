package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEVICE_OFFLINE_THRESHOLD_MS = 30_000L
const val VERY_DRY_SOIL_THRESHOLD = 20

enum class IrrigationMode {
    AUTO,
    MANUAL;

    companion object {
        fun fromRaw(raw: String?): IrrigationMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class AlertType {
    DRY_SOIL,
    OFFLINE,
    SENSOR_FAILURE;

    companion object {
        fun fromRaw(raw: String?): AlertType =
            entries.firstOrNull { it.name == raw } ?: DRY_SOIL
    }
}

enum class AlertSeverity {
    WARNING,
    CRITICAL;

    companion object {
        fun fromRaw(raw: String?): AlertSeverity =
            entries.firstOrNull { it.name == raw } ?: WARNING
    }
}

enum class HistoryRange(val label: String, val durationMs: Long) {
    HOURS_24("24 hours", 24L * 60L * 60L * 1000L),
    DAYS_7("7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 days", 30L * 24L * 60L * 60L * 1000L),
}

@Keep
@IgnoreExtraProperties
data class Garden(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val location: String = "",
    val cropName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Device(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gardenId: String = "",
    val name: String = "",
    val deviceKey: String = "",
    val mode: String = IrrigationMode.AUTO.name,
    val manualPumpOn: Boolean = false,
    val startThreshold: Long = 35L,
    val stopThreshold: Long = 65L,
    val lastSoilMoisture: Long? = null,
    val lastTemperature: Double? = null,
    val lastHumidity: Long? = null,
    val lastPumpOn: Boolean = false,
    val lastSensorOk: Boolean = true,
    val demoMode: Boolean = false,
    val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedMode: IrrigationMode
        get() = IrrigationMode.fromRaw(mode)

    fun checkOnline(nowEpochMs: Long): Boolean {
        val seen = lastSeenAt?.toDate()?.time ?: return false
        return (nowEpochMs - seen) <= DEVICE_OFFLINE_THRESHOLD_MS
    }
}

@Keep
@IgnoreExtraProperties
data class SensorReading(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val gardenId: String = "",
    val soilMoisture: Long = 0L,
    val temperature: Double = 0.0,
    val humidity: Long = 0L,
    val pumpOn: Boolean = false,
    val sensorOk: Boolean = true,
    val demoData: Boolean = false,
    val recordedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FarmAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val gardenId: String = "",
    val type: String = AlertType.DRY_SOIL.name,
    val title: String = "",
    val message: String = "",
    val severity: String = AlertSeverity.WARNING.name,
    val demoData: Boolean = false,
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: AlertType
        get() = AlertType.fromRaw(type)

    val parsedSeverity: AlertSeverity
        get() = AlertSeverity.fromRaw(severity)
}

/**
 * Mirrors POST /api/device/readings request body sent by ESP32 every ~5 seconds.
 */
data class DeviceReadingPayload(
    val deviceKey: String,
    val soilMoisture: Int,
    val temperature: Double,
    val humidity: Int,
    val pumpOn: Boolean,
    val sensorOk: Boolean,
    val demoData: Boolean = false,
)

/**
 * Mirrors POST /api/device/readings response body returned to ESP32.
 */
data class DeviceCommandResponse(
    val mode: IrrigationMode,
    val manualPumpOn: Boolean,
    val startThreshold: Int,
    val stopThreshold: Int,
    val serverMessage: String,
)
