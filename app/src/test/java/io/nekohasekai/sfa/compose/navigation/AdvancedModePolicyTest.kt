package io.nekohasekai.sfa.compose.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AdvancedModePolicyTest {
    @Test
    fun `advanced mode is temporarily unavailable`() {
        assertFalse(AdvancedModePolicy.isAvailable)
        assertFalse(AdvancedModePolicy.coerce(true))
        assertFalse(AdvancedModePolicy.coerce(false))
    }

    @Test
    fun `bottom navigation ignores requested advanced mode`() {
        assertEquals(
            listOf(Screen.Dashboard, Screen.Apps, Screen.Settings),
            bottomNavigationScreens(advancedModeEnabled = true),
        )
    }

    @Test
    fun `advanced routes are redirected to settings`() {
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute(Screen.Log.route))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute(Screen.Groups.route))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute(Screen.Connections.route))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute("connections/detail/tcp-1"))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute("settings/core"))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute("settings/privilege"))
    }

    @Test
    fun `simple routes remain available`() {
        assertEquals(Screen.Dashboard.route, AdvancedModePolicy.coerceRoute(Screen.Dashboard.route))
        assertEquals(Screen.Apps.route, AdvancedModePolicy.coerceRoute(Screen.Apps.route))
        assertEquals(Screen.Settings.route, AdvancedModePolicy.coerceRoute(Screen.Settings.route))
        assertEquals(SETTINGS_ABOUT_ROUTE, AdvancedModePolicy.coerceRoute(SETTINGS_ABOUT_ROUTE))
        assertEquals(Screen.BillingPlans.route, AdvancedModePolicy.coerceRoute(Screen.BillingPlans.route))
    }
}
