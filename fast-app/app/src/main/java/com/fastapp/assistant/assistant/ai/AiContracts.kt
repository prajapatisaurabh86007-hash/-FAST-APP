package com.fastapp.assistant.assistant.ai

enum class AssistantMode {
    OFFLINE,
    HYBRID,
    CLOUD
}

enum class FactProvenance {
    MEASURED,
    ANDROID_REPORTED,
    DERIVED,
    ESTIMATED,
    USER_PROVIDED,
    UNAVAILABLE
}

data class AiFact(
    val key: String,
    val label: String,
    val value: String?,
    val unit: String?,
    val provenance: FactProvenance,
    val observedAtMillis: Long?
)

data class AiActionProposal(
    val actionId: String,
    val displayName: String,
    val explanation: String
) {
    val requiresConfirmation: Boolean get() = true
}

data class AiRequest(
    val requestId: String,
    val text: String,
    val facts: List<AiFact>,
    val approvedMemory: List<String> = emptyList()
)

data class AiResponse(
    val text: String,
    val citedFactKeys: List<String> = emptyList(),
    val limitations: List<String> = emptyList(),
    val actionProposals: List<AiActionProposal> = emptyList(),
    val providerLabel: String
)

sealed interface AiRoute {
    data object Local : AiRoute
    data class Cloud(val reason: String) : AiRoute
    data class LocalFallback(val reason: String) : AiRoute
    data class Unavailable(val reason: String) : AiRoute
}

data class AiRouteConditions(
    val internetAvailable: Boolean,
    val cloudConsentGranted: Boolean,
    val cloudProviderConfigured: Boolean
)

fun selectAiRoute(mode: AssistantMode, conditions: AiRouteConditions): AiRoute =
    when (mode) {
        AssistantMode.OFFLINE -> AiRoute.Local
        AssistantMode.HYBRID -> when {
            !conditions.cloudProviderConfigured ->
                AiRoute.LocalFallback("Cloud AI is not configured; using the on-device assistant.")
            !conditions.cloudConsentGranted ->
                AiRoute.LocalFallback("Cloud AI is off until you enable it.")
            !conditions.internetAvailable ->
                AiRoute.LocalFallback("No internet connection; using the on-device assistant.")
            else -> AiRoute.Cloud("Cloud AI is enabled and available.")
        }
        AssistantMode.CLOUD -> when {
            !conditions.cloudProviderConfigured ->
                AiRoute.Unavailable("A secure FAST AI backend is not configured.")
            !conditions.cloudConsentGranted ->
                AiRoute.Unavailable("Enable cloud processing consent before using Cloud AI.")
            !conditions.internetAvailable ->
                AiRoute.Unavailable("Cloud AI needs an internet connection.")
            else -> AiRoute.Cloud("Cloud AI is enabled and available.")
        }
    }

object AiActionRegistry {
    const val OPEN_STORAGE_SETTINGS = "open_storage_settings"
    const val OPEN_BATTERY_SETTINGS = "open_battery_settings"
    const val OPEN_PRIVACY_SETTINGS = "open_privacy_settings"

    val actions = setOf(
        OPEN_STORAGE_SETTINGS,
        OPEN_BATTERY_SETTINGS,
        OPEN_PRIVACY_SETTINGS
    )

    fun isAllowed(actionId: String): Boolean = actionId in actions
}
