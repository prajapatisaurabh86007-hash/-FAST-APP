package com.fastapp.assistant.assistant

import com.fastapp.assistant.core.DeviceSnapshot
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantEngineTest {
    @Test
    fun perAppBatteryQuestionExplainsRestrictedData() {
        val answer = answerDeviceQuestion("Which application consumes battery?", snapshot())

        assertTrue(answer.message.contains("per-app battery"))
        assertTrue(answer.unavailable.orEmpty().contains("not available"))
    }

    @Test
    fun slowDeviceAnswerUsesMeasuredLowStorageFact() {
        val answer = answerDeviceQuestion(
            "Why is my phone slow?",
            snapshot(storageAvailable = 50, thermalStatus = null)
        )

        assertTrue(answer.message.contains("low free storage"))
        assertTrue(answer.measuredFacts.any { it.contains("Measured storage free: 5%") })
    }

    private fun snapshot(
        storageAvailable: Long = 500,
        thermalStatus: Int? = 0
    ) = DeviceSnapshot(
        ramTotal = 1_000,
        ramAvailable = 800,
        batteryPercent = 80,
        batteryAvailable = true,
        batteryHealth = null,
        charging = false,
        batteryTemperatureC = null,
        storageTotal = 1_000,
        storageAvailable = storageAvailable,
        thermalStatus = thermalStatus
    )
}
