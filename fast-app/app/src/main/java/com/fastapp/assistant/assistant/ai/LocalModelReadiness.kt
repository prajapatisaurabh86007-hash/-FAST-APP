package com.fastapp.assistant.assistant.ai

import java.io.File
import java.io.FileInputStream
import java.net.URI
import java.net.URISyntaxException
import java.security.MessageDigest

data class LocalModelManifest(
    val modelId: String,
    val version: String,
    val license: String,
    val provenanceUrl: String,
    val downloadUrl: String,
    val fileSizeBytes: Long,
    val sha256: String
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

sealed interface ManifestValidation {
    data class Valid(val manifest: LocalModelManifest) : ManifestValidation
    data class Invalid(val reason: String) : ManifestValidation
}

sealed interface ArtifactVerification {
    class Verified internal constructor(
        val file: File,
        val fileSizeBytes: Long,
        val sha256: String
    ) : ArtifactVerification
    data class Rejected(val reason: String) : ArtifactVerification
}

sealed interface LocalModelReadiness {
    data class Ready(val modelId: String, val version: String) : LocalModelReadiness
    data class Blocked(val reason: String) : LocalModelReadiness
}

fun validateLocalModelManifest(manifest: LocalModelManifest): ManifestValidation {
    if (manifest.modelId.isBlank() || manifest.version.isBlank()) {
        return ManifestValidation.Invalid("Model ID and version are required.")
    }
    if (manifest.license.isBlank()) {
        return ManifestValidation.Invalid("A model license must be identified and reviewed.")
    }
    if (!manifest.provenanceUrl.isHttpsUrl() || !manifest.downloadUrl.isHttpsUrl()) {
        return ManifestValidation.Invalid("Model provenance and download URLs must use HTTPS.")
    }
    if (manifest.fileSizeBytes <= 0) {
        return ManifestValidation.Invalid("The exact positive model file size is required.")
    }
    if (!SHA256_PATTERN.matches(manifest.sha256)) {
        return ManifestValidation.Invalid("The model SHA-256 must contain exactly 64 hexadecimal characters.")
    }
    return ManifestValidation.Valid(manifest)
}

fun verifyLocalModelArtifact(
    file: File,
    manifest: LocalModelManifest
): ArtifactVerification {
    if (validateLocalModelManifest(manifest) !is ManifestValidation.Valid) {
        return ArtifactVerification.Rejected("The model manifest is invalid.")
    }
    if (!file.isFile || !file.canRead()) {
        return ArtifactVerification.Rejected("The model file is missing or unreadable.")
    }
    val sizeBeforeHash = file.length()
    if (sizeBeforeHash != manifest.fileSizeBytes) {
        return ArtifactVerification.Rejected("The model file size does not match the manifest.")
    }
    val actualSha256 = try {
        FileInputStream(file).use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(HASH_BUFFER_BYTES)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            digest.digest().toHex()
        }
    } catch (error: Exception) {
        return ArtifactVerification.Rejected("Could not verify the model file: ${error.message ?: "read failed"}.")
    }
    if (file.length() != sizeBeforeHash) {
        return ArtifactVerification.Rejected("The model file changed while its checksum was being verified.")
    }
    return if (actualSha256.equals(manifest.sha256, ignoreCase = true)) {
        ArtifactVerification.Verified(file, sizeBeforeHash, actualSha256)
    } else {
        ArtifactVerification.Rejected("The model SHA-256 does not match the manifest.")
    }
}

fun evaluateLocalModelReadiness(
    manifest: LocalModelManifest?,
    artifact: ArtifactVerification?,
    device: DeviceModelCapabilities,
    runtime: ModelRuntimeDescriptor?
): LocalModelReadiness {
    if (manifest == null || artifact !is ArtifactVerification.Verified) {
        return LocalModelReadiness.Blocked("No locally verified model artifact is available.")
    }
    val validation = validateLocalModelManifest(manifest)
    if (validation !is ManifestValidation.Valid) {
        return LocalModelReadiness.Blocked("Model metadata has not passed validation.")
    }
    if (artifact.fileSizeBytes != manifest.fileSizeBytes ||
        !artifact.sha256.equals(manifest.sha256, ignoreCase = true) ||
        artifact.file.length() != artifact.fileSizeBytes
    ) {
        return LocalModelReadiness.Blocked("The verified model file does not match this manifest or has changed.")
    }
    if (runtime == null || !runtime.nativeLibraryLoaded) {
        return LocalModelReadiness.Blocked("The native model runtime is not installed or loaded.")
    }
    if (device.apiLevel < runtime.minimumApiLevel) {
        return LocalModelReadiness.Blocked("The model runtime requires Android API ${runtime.minimumApiLevel} or newer.")
    }
    if (device.supportedAbis.none(runtime.supportedAbis::contains)) {
        return LocalModelReadiness.Blocked("The model runtime does not support this device's CPU ABI.")
    }
    if (device.logicalProcessorCount <= 0) {
        return LocalModelReadiness.Blocked("Android did not report an available processor for model inference.")
    }
    if (runtime.minimumApiLevel < 26 ||
        runtime.supportedAbis.isEmpty() ||
        runtime.minimumTotalRamBytes <= 0 ||
        runtime.minimumAvailableRamBytes <= 0 ||
        runtime.minimumFreeStorageBytes <= 0
    ) {
        return LocalModelReadiness.Blocked("The native runtime requirements are incomplete or invalid.")
    }
    if (device.totalRamBytes < runtime.minimumTotalRamBytes ||
        device.availableRamBytes < runtime.minimumAvailableRamBytes
    ) {
        return LocalModelReadiness.Blocked("Available device memory is below the runtime's verified requirement.")
    }
    if (device.freeStorageBytes < maxOf(manifest.fileSizeBytes, runtime.minimumFreeStorageBytes)) {
        return LocalModelReadiness.Blocked("Free storage is below the model download or runtime requirement.")
    }
    if (device.thermalStatus != null && device.thermalStatus >= THERMAL_STATUS_SEVERE) {
        return LocalModelReadiness.Blocked("Android reports a severe thermal state; wait for the device to cool before inference.")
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

private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }

private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
private const val HASH_BUFFER_BYTES = 64 * 1024
private const val THERMAL_STATUS_SEVERE = 3
