package com.fastapp.assistant.core

import android.content.Context

object AppConfig {
    const val VERSION_NAME = "1.2.0"
    const val INTERNAL_API_VERSION = 1
    const val DATABASE_SCHEMA_VERSION = 2
    const val SNAPSHOT_INTERVAL_MS = 15_000L
    const val HISTORY_LIMIT = 30

    fun isFeatureEnabled(context: Context, feature: Feature): Boolean =
        context.getSharedPreferences("fast_app_config", Context.MODE_PRIVATE)
            .getBoolean("feature_${feature.key}", feature.enabledByDefault)
}

enum class Feature(
    val key: String,
    val title: String,
    val enabledByDefault: Boolean = true
) {
    PRIVACY("privacy", "Privacy review"),
    APP_INTELLIGENCE("app_intelligence", "App intelligence"),
    PERFORMANCE("performance", "Performance analyzer"),
    ASSISTANT("assistant", "Smart assistant"),
    DIAGNOSTICS("diagnostics", "Device diagnostics"),
    BUSINESS_DASHBOARD("business_dashboard", "Professional dashboard"),
    PDF_REPORTS("pdf_reports", "PDF reports"),
    SETTINGS("settings", "Settings")
}

object FeatureRegistry {
    const val API_VERSION = AppConfig.INTERNAL_API_VERSION
    val features: Map<String, Feature> = Feature.entries.associateBy(Feature::key)
}
