package com.fastapp.assistant.diagnostics

import com.fastapp.assistant.core.DeviceSnapshot

data class ScoreComponent(
    val name: String,
    val score: Int,
    val explanation: String
)

data class PerformanceScore(
    val value: Int,
    val confidence: String,
    val components: List<ScoreComponent>
) {
    val grade: String
        get() = when (value) {
            in 90..100 -> "Excellent"
            in 75..89 -> "Very Good"
            in 60..74 -> "Good"
            in 40..59 -> "Average"
            in 20..39 -> "Poor"
            else -> "Critical"
        }
}

internal fun calculatePerformanceScore(snapshot: DeviceSnapshot): PerformanceScore? {
    val components = buildList {
        if (snapshot.ramTotal > 0) {
            val usedPercent = snapshot.ramUsedPercent
            add(
                ScoreComponent(
                    "Memory headroom",
                    (100 - usedPercent).coerceIn(0, 100),
                    "Based on Android's available-memory reading (${usedPercent}% currently used)."
                )
            )
        }
        if (snapshot.storageTotal > 0) {
            val freePercent = snapshot.storageAvailablePercent
            val score = when {
                freePercent >= 20 -> 100
                freePercent >= 10 -> 75 + ((freePercent - 10) * 2.5).toInt()
                freePercent >= 5 -> 40 + ((freePercent - 5) * 7).toInt()
                else -> (freePercent * 8).toInt()
            }
            add(
                ScoreComponent(
                    "Storage headroom",
                    score.coerceIn(0, 100),
                    "Based on free internal storage (${freePercent}% available); storage health is not exposed."
                )
            )
        }
        snapshot.thermalStatus?.let { status ->
            val thermalScore = when (status) {
                0, 1 -> 100
                2 -> 80
                3 -> 55
                4 -> 30
                else -> 10
            }
            add(
                ScoreComponent(
                    "Thermal status",
                    thermalScore,
                    "Android thermal state: ${snapshot.thermalLabel}."
                )
            )
        }
    }

    if (components.size < 2) return null
    val score = components.map { it.score }.average().toInt().coerceIn(0, 100)
    return PerformanceScore(
        value = score,
        confidence = if (components.size >= 3) "Good · 3 measured signals" else "Limited · 2 measured signals",
        components = components
    )
}
