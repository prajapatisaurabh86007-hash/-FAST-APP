package com.fastapp.assistant.assistant

import com.fastapp.assistant.core.DeviceSnapshot
import java.util.Locale

data class AssistantAnswer(
    val message: String,
    val measuredFacts: List<String>,
    val unavailable: String? = null
)

internal fun answerDeviceQuestion(question: String, snapshot: DeviceSnapshot): AssistantAnswer {
    val query = question.trim().lowercase(Locale.ROOT)
    if (query.isBlank()) {
        return AssistantAnswer("Ask about speed, battery, storage, memory, temperature, or app permissions.", emptyList())
    }

    return when {
        listOf("slow", "lag", "performance", "bottleneck", "speed").any(query::contains) ->
            performanceAnswer(snapshot)
        listOf("permission", "privacy", "access").any(query::contains) ->
            AssistantAnswer(
                "Open Privacy Center to review declared sensitive permissions and jump to Android's permission controls. A granted permission does not prove that an app is actively using it.",
                emptyList(),
                "Recent cross-app access history is controlled by Android's Privacy Dashboard and is not fully readable by ordinary apps."
            )
        listOf("battery", "power", "charge").any(query::contains) ->
            AssistantAnswer(
                if (snapshot.batteryAvailable) {
                    if (snapshot.charging) "Your device is charging. For per-app battery consumption, review Android Battery settings; that breakdown is not exposed to FAST APP."
                    else "Your device is not currently charging. FAST APP can read battery level, but not a trustworthy per-app battery-usage ranking."
                } else {
                    "Battery information is unavailable right now. Check Android Battery settings for device and per-app details."
                },
                if (snapshot.batteryAvailable) listOf("Measured battery level: ${snapshot.batteryPercent}%") else emptyList(),
                "Per-app battery consumption is not available through the standard public APIs used by FAST APP."
            )
        listOf("storage", "space", "free").any(query::contains) ->
            AssistantAnswer(
                if (snapshot.storageTotal > 0) {
                    "You have ${snapshot.storageAvailableReadable} free out of ${snapshot.storageTotalReadable}. If space is tight, review large downloads and app data in Android Storage settings; FAST APP cannot clear another app's cache directly."
                } else {
                    "Storage measurements are unavailable. Open Android Storage settings to inspect usage."
                },
                if (snapshot.storageTotal > 0) listOf("Measured free internal storage: ${snapshot.storageAvailablePercent}%") else emptyList()
            )
        listOf("ram", "memory", "background").any(query::contains) ->
            AssistantAnswer(
                if (snapshot.ramTotal > 0) {
                    "Android reports ${snapshot.ramAvailableReadable} available of ${snapshot.ramTotalReadable}. High memory use is not automatically a problem: Android reclaims memory as needed. If apps reload often, close only apps you are not using or restart the phone."
                } else {
                    "Memory information is unavailable. Android's system memory screen may provide additional details."
                },
                if (snapshot.ramTotal > 0) listOf("Measured system memory in use: ${snapshot.ramUsedPercent}%") else emptyList()
            )
        listOf("temperature", "hot", "thermal", "overheat").any(query::contains) ->
            AssistantAnswer(
                "Android thermal status is ${snapshot.thermalLabel}. Let the phone cool in a ventilated place if it feels hot; avoid direct sun and pause intensive use.",
                snapshot.thermalStatus?.let { listOf("Measured Android thermal status: ${snapshot.thermalLabel}") }.orEmpty(),
                if (snapshot.thermalStatus == null) "Thermal status is unavailable on this Android version or device." else null
            )
        else ->
            AssistantAnswer(
                "I can help interpret measured memory, storage, battery level, and Android thermal status. Try asking about one of those, or run Device Diagnostics for a broader report.",
                listOfNotNull(
                    snapshot.ramTotal.takeIf { it > 0 }?.let { "RAM in use: ${snapshot.ramUsedPercent}%" },
                    snapshot.storageTotal.takeIf { it > 0 }?.let { "Storage free: ${snapshot.storageAvailablePercent}%" },
                    snapshot.batteryAvailable.takeIf { it }?.let { "Battery: ${snapshot.batteryPercent}%" }
                )
            )
    }
}

private fun performanceAnswer(snapshot: DeviceSnapshot): AssistantAnswer {
    val possibleCauses = buildList {
        if (snapshot.ramTotal > 0 && (snapshot.ramUsedPercent >= 85 || snapshot.ramAvailable < 400L * 1024 * 1024)) {
            add("high system memory use may contribute to app reloads")
        }
        if (snapshot.storageTotal > 0 && snapshot.storageAvailablePercent < 10) {
            add("low free storage may interfere with app updates and temporary data")
        }
        if (snapshot.thermalStatus != null && snapshot.thermalStatus >= 3) {
            add("Android reports a severe thermal state, which may lead the device to reduce performance")
        }
    }
    val facts = buildList {
        if (snapshot.ramTotal > 0) add("Measured RAM in use: ${snapshot.ramUsedPercent}%")
        if (snapshot.storageTotal > 0) add("Measured storage free: ${snapshot.storageAvailablePercent}%")
        snapshot.thermalStatus?.let { add("Measured Android thermal status: ${snapshot.thermalLabel}") }
    }
    val message = when {
        possibleCauses.isNotEmpty() ->
            "Measured conditions that could contribute: ${possibleCauses.joinToString("; ")}. These are possible contributors, not proof of the cause. Close only apps you do not need, review large files in Android Storage settings, and let the device cool if needed."
        facts.size >= 2 ->
            "Current measured memory, storage, and thermal readings show no strong warning by FAST APP's thresholds. The cause may be app-specific or outside the data Android exposes here; update the affected app and check its own support tools."
        else ->
            "There is not enough measured data to assess common device-side contributors. Open Android settings to review performance and storage."
    }
    return AssistantAnswer(
        message = message,
        measuredFacts = facts,
        unavailable = "FAST APP cannot read system-wide CPU load, another app's private crash logs, or internal app performance."
    )
}
