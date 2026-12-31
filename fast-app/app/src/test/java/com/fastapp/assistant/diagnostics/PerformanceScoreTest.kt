package com.fastapp.assistant.diagnostics

import com.fastapp.assistant.core.DeviceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PerformanceScoreTest {
    @Test
    fun scoreIsUnavailableWithFewerThanTwoSignals() {
        val result = calculatePerformanceScore(snapshot(storageTotal = 0, thermalStatus = null))

        assertNull(result)
    }

    @Test
    fun scoreUsesTheMeanOfAvailableMeasuredSignals() {
        val result = calculatePerformanceScore(snapshot())

        assertEquals(100, result?.value)
        assertEquals("Good · 3 measured signals", result?.confidence)
    }

    @Test
    fun limitedConfidenceIsReportedWhenOnlyTwoSignalsAreAvailable() {
        val result = calculatePerformanceScore(snapshot(thermalStatus = null))

        assertEquals("Limited · 2 measured signals", result?.confidence)
    }

    private fun snapshot(
        storageTotal: Long = 1_000,
        thermalStatus: Int? = 0
    ) = DeviceSnapshot(
        ramTotal = 1_000,
        ramAvailable = 1_000,
        batteryPercent = 80,
        batteryAvailable = true,
        batteryHealth = "Good",
        charging = false,
        batteryTemperatureC = null,
        storageTotal = storageTotal,
        storageAvailable = storageTotal,
        thermalStatus = thermalStatus
    )
}
