package com.fastapp.assistant.assistant.ai

import kotlinx.coroutines.flow.Flow

data class ModelRuntimeDescriptor(
    val runtimeName: String,
    val runtimeVersion: String,
    val minimumApiLevel: Int,
    val supportedAbis: Set<String>,
    val minimumTotalRamBytes: Long,
    val minimumAvailableRamBytes: Long,
    val minimumFreeStorageBytes: Long,
    val nativeLibraryLoaded: Boolean
)

sealed interface AiModelAvailability {
    data class Available(val modelId: String, val version: String) : AiModelAvailability
    data class Unavailable(val reason: String) : AiModelAvailability
}

sealed interface AiModelLoadResult {
    data object Loaded : AiModelLoadResult
    data class Failed(val reason: String) : AiModelLoadResult
}

sealed interface AiGenerationEvent {
    data class Token(val text: String) : AiGenerationEvent
    data class Completed(val response: AiResponse) : AiGenerationEvent
    data class Failed(val reason: String) : AiGenerationEvent
}

interface AiModelProvider {
    val providerId: String
    fun availability(): AiModelAvailability
    suspend fun load(artifact: ArtifactVerification.Verified): AiModelLoadResult
    fun generate(request: AiRequest): Flow<AiGenerationEvent>
    suspend fun unload()
}
