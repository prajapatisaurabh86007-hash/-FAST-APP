package com.fastapp.assistant.assistant.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiContractsTest {
    @Test
    fun offlineModeNeverSelectsCloud() {
        val route = selectAiRoute(
            AssistantMode.OFFLINE,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = true, cloudProviderConfigured = true)
        )

        assertEquals(AiRoute.Local, route)
    }

    @Test
    fun hybridModeFallsBackLocallyWithoutConsentOrConnectivity() {
        val noConsent = selectAiRoute(
            AssistantMode.HYBRID,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = false, cloudProviderConfigured = true)
        )
        val offline = selectAiRoute(
            AssistantMode.HYBRID,
            AiRouteConditions(internetAvailable = false, cloudConsentGranted = true, cloudProviderConfigured = true)
        )

        assertTrue(noConsent is AiRoute.LocalFallback)
        assertTrue(offline is AiRoute.LocalFallback)
    }

    @Test
    fun cloudModeRefusesRequestsWithoutExplicitConsent() {
        val route = selectAiRoute(
            AssistantMode.CLOUD,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = false, cloudProviderConfigured = true)
        )

        assertTrue(route is AiRoute.Unavailable)
    }

    @Test
    fun cloudRouteRequiresConsentNetworkAndConfiguredProvider() {
        val route = selectAiRoute(
            AssistantMode.HYBRID,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = true, cloudProviderConfigured = true)
        )

        assertTrue(route is AiRoute.Cloud)
    }

    @Test
    fun hybridModeFallsBackWhenBackendIsMissingEvenWithConsentAndNetwork() {
        val route = selectAiRoute(
            AssistantMode.HYBRID,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = true, cloudProviderConfigured = false)
        )

        assertTrue(route is AiRoute.LocalFallback)
    }

    @Test
    fun hybridModeExplainsMissingBackendBeforeConsentStatus() {
        val route = selectAiRoute(
            AssistantMode.HYBRID,
            AiRouteConditions(internetAvailable = true, cloudConsentGranted = false, cloudProviderConfigured = false)
        )

        assertTrue(route is AiRoute.LocalFallback)
        assertTrue((route as AiRoute.LocalFallback).reason.contains("not configured"))
    }

    @Test
    fun actionRegistryRejectsArbitraryActionIds() {
        assertTrue(AiActionRegistry.isAllowed(AiActionRegistry.OPEN_STORAGE_SETTINGS))
        assertFalse(AiActionRegistry.isAllowed("run_shell_command"))
    }
}
