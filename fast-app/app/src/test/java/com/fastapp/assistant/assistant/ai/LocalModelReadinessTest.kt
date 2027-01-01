package com.fastapp.assistant.assistant.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelReadinessTest {
    @Test
    fun absentOrUnverifiedModelCannotBeActivated() {
        assertTrue(
            evaluateLocalModelReadiness(null, capableDevice()) is LocalModelReadiness.Blocked
        )
        assertTrue(
            evaluateLocalModelReadiness(manifest(artifactVerified = false), capableDevice()) is
                LocalModelReadiness.Blocked
        )
    }

    @Test
    fun validVerifiedManifestPassesCapabilityChecks() {
        assertEquals(
            LocalModelReadiness.Ready("SmolLM2-360M-Instruct", "experimental-1"),
            evaluateLocalModelReadiness(manifest(), capableDevice())
        )
    }

    @Test
    fun blocksUnsupportedAbiAndInsufficientResources() {
        val unsupportedAbi = capableDevice().copy(supportedAbis = listOf("x86"))
        val lowMemory = capableDevice().copy(availableRamBytes = 100)
        val lowStorage = capableDevice().copy(freeStorageBytes = 100)

        assertTrue(evaluateLocalModelReadiness(manifest(), unsupportedAbi) is LocalModelReadiness.Blocked)
        assertTrue(evaluateLocalModelReadiness(manifest(), lowMemory) is LocalModelReadiness.Blocked)
        assertTrue(evaluateLocalModelReadiness(manifest(), lowStorage) is LocalModelReadiness.Blocked)
    }

    @Test
    fun blocksOldAndroidThermalStateAndMalformedArtifactMetadata() {
        val oldAndroid = capableDevice().copy(apiLevel = 32)
        val hotDevice = capableDevice().copy(thermalStatus = 3)
        val malformedHash = manifest().copy(sha256 = "not-a-checksum")
        val nonHttpsDownload = manifest().copy(downloadUrl = "http://models.example.invalid/model.gguf")

        assertTrue(evaluateLocalModelReadiness(manifest(), oldAndroid) is LocalModelReadiness.Blocked)
        assertTrue(evaluateLocalModelReadiness(manifest(), hotDevice) is LocalModelReadiness.Blocked)
        assertTrue(evaluateLocalModelReadiness(malformedHash, capableDevice()) is LocalModelReadiness.Blocked)
        assertTrue(evaluateLocalModelReadiness(nonHttpsDownload, capableDevice()) is LocalModelReadiness.Blocked)
    }

    private fun manifest(artifactVerified: Boolean = true) = LocalModelManifest(
        modelId = "SmolLM2-360M-Instruct",
        version = "experimental-1",
        license = "Apache-2.0",
        provenanceUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct",
        downloadUrl = "https://models.example.invalid/smollm2.gguf",
        fileSizeBytes = 100,
        sha256 = "a".repeat(64),
        minimumApiLevel = 33,
        supportedAbis = setOf("arm64-v8a"),
        minimumTotalRamBytes = 1_000,
        minimumAvailableRamBytes = 500,
        minimumFreeStorageBytes = 200,
        artifactVerified = artifactVerified
    )

    private fun capableDevice() = DeviceModelCapabilities(
        apiLevel = 35,
        supportedAbis = listOf("arm64-v8a"),
        totalRamBytes = 2_000,
        availableRamBytes = 1_000,
        freeStorageBytes = 2_000,
        logicalProcessorCount = 8,
        thermalStatus = 0
    )
}
