package com.fastapp.assistant.core

import android.os.PowerManager
import java.util.Locale

internal data class DeviceSnapshot(
    val ramTotal: Long,
    val ramAvailable: Long,
    val batteryPercent: Int,
    val batteryAvailable: Boolean,
    val batteryHealth: String?,
    val charging: Boolean,
    val batteryTemperatureC: Float?,
    val storageTotal: Long,
    val storageAvailable: Long,
    val thermalStatus: Int?
) {
    val ramUsedPercent: Int
        get() = if (ramTotal > 0) (((ramTotal - ramAvailable) * 100) / ramTotal).toInt().coerceIn(0, 100) else 0
    val storageUsedPercent: Int
        get() = if (storageTotal > 0) (((storageTotal - storageAvailable) * 100) / storageTotal).toInt().coerceIn(0, 100) else 0
    val storageAvailablePercent: Int
        get() = if (storageTotal > 0) ((storageAvailable * 100) / storageTotal).toInt().coerceIn(0, 100) else 0
    val ramTotalReadable: String get() = formatBytes(ramTotal)
    val ramAvailableReadable: String get() = formatBytes(ramAvailable)
    val storageTotalReadable: String get() = formatBytes(storageTotal)
    val storageAvailableReadable: String get() = formatBytes(storageAvailable)
    val thermalLabel: String get() = thermalLabel(thermalStatus)
}

private fun formatBytes(bytes: Long): String =
    if (bytes <= 0L) "Unavailable" else String.format(Locale.getDefault(), "%.1f GB", bytes / (1024.0 * 1024 * 1024))

internal fun thermalLabel(status: Int?): String = when (status) {
    null -> "Not available"
    PowerManager.THERMAL_STATUS_NONE -> "Normal"
    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown warning"
    else -> "Unknown"
}
