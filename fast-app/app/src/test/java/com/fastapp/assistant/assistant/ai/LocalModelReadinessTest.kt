package com.fastapp.assistant.assistant.ai

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelReadinessTest {
    @Test
    fun validatesRequiredManifestFieldsAndHttpsSources() {
        assertTrue(validateLocalModelManifest(manifest()) is ManifestValidation.Valid)
        assertTrue(
            validateLocalModelManifest(manifest().copy(downloadUrl = "http://models.example.invalid/model.gguf"))
                is ManifestValidation.Invalid
        )
        assertTrue(
            validateLocalModelManifest(manifest().copy(sha256 = "not-a-checksum"))
                is ManifestValidation.Invalid
        )
        assertTrue(
            validateLocalModelManifest(manifest().copy(fileSizeBytes = 0))
                is ManifestValidation.Invalid
        )
        assertTrue(
            validateLocalModelManifest(manifest().copy(license = ""))
                is ManifestValidation.Invalid
        )
    }

    @Test
    fun verifiesExactFileLengthAndSha256() {
        val file = File.createTempFile("fast-ai-model-test", ".gguf")
        try {
            file.writeText("hello")
            val knownDigest = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"
            val validManifest = manifest().copy(fileSizeBytes = 5, sha256 = knownDigest)

            assertTrue(verifyLocalModelArtifact(file, validManifest) is ArtifactVerification.Verified)
            assertTrue(
                verifyLocalModelArtifact(file, validManifest.copy(fileSizeBytes = 6))
                    is ArtifactVerification.Rejected
            )
            assertTrue(
                verifyLocalModelArtifact(file, validManifest.copy(sha256 = "a".repeat(64)))
                    is ArtifactVerification.Rejected
            )
        } finally {
            file.delete()
        }
    }

    @Test
    fun missingArtifactAndRuntimeDoNotBecomeReady() {
        assertTrue(
            evaluateLocalModelReadiness(
                manifest(),
                null,
                capableDevice(),
                runtime(nativeLibraryLoaded = true)
            ) is LocalModelReadiness.Blocked
        )
        withVerifiedArtifact { artifact ->
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    capableDevice(),
                    runtime(nativeLibraryLoaded = false)
                ) is LocalModelReadiness.Blocked
            )
        }
    }

    @Test
    fun readyRequiresVerifiedArtifactLoadedRuntimeAndCompatibleDevice() {
        withVerifiedArtifact { artifact ->
            assertEquals(
                LocalModelReadiness.Ready("SmolLM2-360M-Instruct", "experimental-1"),
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    capableDevice(),
                    runtime(nativeLibraryLoaded = true)
                )
            )
            val unsupportedAbi = capableDevice().copy(supportedAbis = listOf("x86"))
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    unsupportedAbi,
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    capableDevice().copy(availableRamBytes = 100),
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    capableDevice().copy(thermalStatus = 3),
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
        }
    }

    @Test
    fun invalidManifestAndUnavailableRuntimeReturnExplicitFailures() {
        withVerifiedArtifact { artifact ->
            val invalidManifest = manifest().copy(sha256 = "bad")
            assertTrue(verifyLocalModelArtifact(artifact.file, invalidManifest) is ArtifactVerification.Rejected)
            assertTrue(
                evaluateLocalModelReadiness(
                    invalidManifest,
                    artifact,
                    capableDevice(),
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest().copy(sha256 = "b".repeat(64)),
                    artifact,
                    capableDevice(),
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
            assertTrue(
                evaluateLocalModelReadiness(
                    manifest(),
                    artifact,
                    capableDevice().copy(apiLevel = 32),
                    runtime(nativeLibraryLoaded = true)
                ) is LocalModelReadiness.Blocked
            )
        }
    }

    private fun withVerifiedArtifact(block: (ArtifactVerification.Verified) -> Unit) {
        val file = File.createTempFile("fast-ai-model-test", ".gguf")
        try {
            file.writeText("hello")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("hello".toByteArray())
                .joinToString("") { "%02x".format(it) }
            val result = verifyLocalModelArtifact(
                file,
                manifest().copy(fileSizeBytes = 5, sha256 = digest)
            )
            assertTrue(result is ArtifactVerification.Verified)
            block(result as ArtifactVerification.Verified)
        } finally {
            file.delete()
        }
    }

    private fun manifest() = LocalModelManifest(
        modelId = "SmolLM2-360M-Instruct",
        version = "experimental-1",
        license = "Apache-2.0",
        provenanceUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct",
        downloadUrl = "https://models.example.invalid/model.gguf",
        fileSizeBytes = 5,
        sha256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"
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

    private fun runtime(nativeLibraryLoaded: Boolean) = ModelRuntimeDescriptor(
        runtimeName = "llama.cpp",
        runtimeVersion = "not-integrated",
        minimumApiLevel = 33,
        supportedAbis = setOf("arm64-v8a"),
        minimumTotalRamBytes = 1_000,
        minimumAvailableRamBytes = 500,
        minimumFreeStorageBytes = 200,
        nativeLibraryLoaded = nativeLibraryLoaded
    )
}
