package com.fastapp.assistant.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.fastapp.assistant.assistant.ai.DeviceModelCapabilities

internal fun readDeviceModelCapabilities(context: Context): DeviceModelCapabilities {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
    val storage = StatFs(Environment.getDataDirectory().path)
    val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    } else {
        null
    }
    return DeviceModelCapabilities(
        apiLevel = Build.VERSION.SDK_INT,
        supportedAbis = Build.SUPPORTED_ABIS.toList(),
        totalRamBytes = memory.totalMem,
        availableRamBytes = memory.availMem,
        freeStorageBytes = storage.availableBytes,
        logicalProcessorCount = Runtime.getRuntime().availableProcessors(),
        thermalStatus = thermalStatus
    )
}
