package com.fastapp.assistant.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs

internal fun readDeviceSnapshot(context: Context): DeviceSnapshot {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra("level", 0) ?: 0
    val scale = battery?.getIntExtra("scale", 100)?.coerceAtLeast(1) ?: 100
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val health = battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
    val healthLabel = when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
        BatteryManager.BATTERY_HEALTH_DEAD -> "End of life"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Reported fault"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> null
    }
    val temperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
        ?.takeIf { it >= 0 }
        ?.div(10f)
    val fileSystem = StatFs(Environment.getDataDirectory().path)
    val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    } else null

    return DeviceSnapshot(
        ramTotal = memory.totalMem,
        ramAvailable = memory.availMem,
        batteryPercent = ((level * 100f) / scale).toInt().coerceIn(0, 100),
        batteryAvailable = battery != null,
        batteryHealth = healthLabel,
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL,
        batteryTemperatureC = temperature,
        storageTotal = fileSystem.totalBytes,
        storageAvailable = fileSystem.availableBytes,
        thermalStatus = thermal
    )
}
