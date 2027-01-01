package com.fastapp.assistant.assistant.ai

import java.net.URI
import java.net.URISyntaxException

data class LocalModelManifest(
    val modelId: String,
    val version: String,
    val license: String,
    val provenanceUrl: String,
    val downloadUrl: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val minimumApiLevel: Int,
    val supportedAbis: Set<String>,
    val minimumTotalRamBytes: Long,
    val minimumAvailableRamBytes: Long,
    val minimumFreeStorageBytes: Long,
    val artifactVerified: Boolean
)

data class DeviceModelCapabilities(
    val apiLevel: Int,
    val supportedAbis: List<String>,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val freeStorageBytes: Long,
    val logicalProcessorCount: Int,
    val thermalStatus: Int?
)

sealed interface LocalModelReadiness {
    data class Ready(val modelId: String, val version: String) : LocalModelReadiness
    data class Blocked(val reason: String) : LocalModelReadiness
}

fun evaluateLocalModelReadiness(
    manifest: LocalModelManifest?,
    device: DeviceModelCapabilities
): LocalModelReadiness {
    if (manifest == null) {
        return LocalModelReadiness.Blocked("No verified model manifest is configured.")
    }
    if (!manifest.artifactVerified ||
        manifest.modelId.isBlank() ||
        manifest.version.isBlank() ||
        manifest.license.isBlank() ||
        !manifest.provenanceUrl.isHttpsUrl() ||
        !manifest.downloadUrl.isHttpsUrl() ||
        manifest.fileSizeBytes <= 0 ||
        !SHA256_PATTERN.matches(manifest.sha256) ||
        manifest.minimumApiLevel < 26 ||
        manifest.supportedAbis.isEmpty() ||
        manifest.minimumTotalRamBytes <= 0 ||
        manifest.minimumAvailableRamBytes <= 0 ||
        manifest.minimumFreeStorageBytes <= 0
    ) {
        return LocalModelReadiness.Blocked("Model provenance, license, HTTPS source, size, or SHA-256 verification is incomplete.")
    }
    if (device.logicalProcessorCount <= 0) {
        return LocalModelReadiness.Blocked("Android did not report an available processor for model inference.")
    }
    if (device.apiLevel < manifest.minimumApiLevel) {
        return LocalModelReadiness.Blocked("This model runtime requires Android API ${manifest.minimumApiLevel} or newer.")
    }
    if (device.supportedAbis.none(manifest.supportedAbis::contains)) {
        return LocalModelReadiness.Blocked("This model runtime does not support this device's CPU ABI.")
    }
    if (device.totalRamBytes < manifest.minimumTotalRamBytes ||
        device.availableRamBytes < manifest.minimumAvailableRamBytes
    ) {
        return LocalModelReadiness.Blocked("Available device memory is below the model runtime's verified requirement.")
    }
    if (device.freeStorageBytes < maxOf(manifest.fileSizeBytes, manifest.minimumFreeStorageBytes)) {
        return LocalModelReadiness.Blocked("Free storage is below the model download or runtime requirement.")
    }
    if (device.thermalStatus != null && device.thermalStatus >= THERMAL_STATUS_SEVERE) {
        return LocalModelReadiness.Blocked("Android reports a severe thermal state; wait for the device to cool before model inference.")
    }
    return LocalModelReadiness.Ready(manifest.modelId, manifest.version)
}

private fun String.isHttpsUrl(): Boolean =
    try {
        val uri = URI(this)
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    } catch (_: URISyntaxException) {
        false
    }

private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
private const val THERMAL_STATUS_SEVERE = 3
