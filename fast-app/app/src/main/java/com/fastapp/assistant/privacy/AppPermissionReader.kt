package com.fastapp.assistant.privacy

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal data class PermissionLine(
    val label: String,
    val granted: Boolean,
    val explanation: String,
    val sensitivity: String
)

private data class PermissionDefinition(
    val permission: String,
    val label: String,
    val explanation: String,
    val sensitivity: String
)

internal fun readAppPermissions(context: Context, packageName: String): List<PermissionLine> =
    try {
        val packageManager = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        }
        val names = info.requestedPermissions ?: emptyArray()
        val flags = info.requestedPermissionsFlags ?: IntArray(names.size)
        val relevant = listOf(
            PermissionDefinition("android.permission.ACCESS_FINE_LOCATION", "Precise location", "Can reveal the device's precise location.", "Sensitive"),
            PermissionDefinition("android.permission.ACCESS_COARSE_LOCATION", "Approximate location", "Can reveal an approximate location.", "Sensitive"),
            PermissionDefinition("android.permission.ACCESS_BACKGROUND_LOCATION", "Background location", "Can allow location access while the app is not in use.", "Sensitive"),
            PermissionDefinition("android.permission.CAMERA", "Camera", "Allows camera access when granted and used by the app.", "Sensitive"),
            PermissionDefinition("android.permission.RECORD_AUDIO", "Microphone", "Allows audio recording when granted and used by the app.", "Sensitive"),
            PermissionDefinition("android.permission.READ_CONTACTS", "Contacts", "Can expose contacts stored on the device.", "Sensitive"),
            PermissionDefinition("android.permission.WRITE_CONTACTS", "Modify contacts", "Can add or change contacts.", "Sensitive"),
            PermissionDefinition("android.permission.READ_CALENDAR", "Calendar", "Can expose calendar events and schedules.", "Sensitive"),
            PermissionDefinition("android.permission.READ_CALL_LOG", "Call logs", "Can expose call history.", "Sensitive"),
            PermissionDefinition("android.permission.READ_SMS", "SMS", "Can expose text messages; Android heavily restricts this access.", "Sensitive"),
            PermissionDefinition("android.permission.READ_PHONE_STATE", "Phone state", "Can expose device or telephony state, depending on Android version.", "Review"),
            PermissionDefinition("android.permission.BODY_SENSORS", "Body sensors", "Can expose supported health or motion sensor data.", "Sensitive"),
            PermissionDefinition("android.permission.READ_MEDIA_IMAGES", "Photos", "Allows access to selected or available images, depending on Android version.", "Sensitive"),
            PermissionDefinition("android.permission.READ_MEDIA_VIDEO", "Videos", "Allows access to selected or available videos, depending on Android version.", "Sensitive"),
            PermissionDefinition("android.permission.READ_MEDIA_AUDIO", "Audio files", "Can expose audio files available to the app.", "Sensitive"),
            PermissionDefinition("android.permission.READ_EXTERNAL_STORAGE", "Shared storage (legacy)", "Can expose shared files on older Android versions.", "Sensitive"),
            PermissionDefinition("android.permission.POST_NOTIFICATIONS", "Notifications", "Allows the app to post notifications.", "Review"),
            PermissionDefinition("android.permission.BLUETOOTH_CONNECT", "Nearby devices", "Can allow connections to nearby Bluetooth devices.", "Review")
        )
        relevant.mapNotNull { definition ->
            val index = names.indexOf(definition.permission)
            if (index < 0) null else PermissionLine(
                definition.label,
                ((flags.getOrNull(index) ?: 0) and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0,
                definition.explanation,
                definition.sensitivity
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
