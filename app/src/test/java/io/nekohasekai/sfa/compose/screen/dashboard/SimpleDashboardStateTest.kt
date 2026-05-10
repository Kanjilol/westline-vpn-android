package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.provisioning.BootAutoStartAction
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.provisioning.ProvisioningStatusCopy
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import io.nekohasekai.sfa.provisioning.resolveBootAutoStartAction
import io.nekohasekai.sfa.provisioning.resolveProvisioningStatusPresentation
import io.nekohasekai.sfa.provisioning.requiresEntitlementStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleDashboardStateTest {
    @Test
    fun `expired subscription wins over started vpn state`() {
        val heroState = resolveSimpleDashboardHeroState(
            serviceStatus = Status.Started,
            provisioningState = ProvisioningState.Expired,
        )

        assertEquals(SimpleDashboardHeroState.Blocked, heroState)
    }

    @Test
    fun `starting vpn remains connecting while provisioning is active`() {
        val heroState = resolveSimpleDashboardHeroState(
            serviceStatus = Status.Starting,
            provisioningState = ProvisioningState.TrialActive,
        )

        assertEquals(SimpleDashboardHeroState.Connecting, heroState)
    }

    @Test
    fun `payment required uses shared copy key`() {
        val snapshot = ProvisioningSnapshot(
            state = ProvisioningState.Expired,
            subscriptionStatus = RemoteSubscriptionStatus.PAYMENT_REQUIRED,
        )

        val presentation = resolveProvisioningStatusPresentation(
            snapshot = snapshot,
            restoreOnlyVariant = false,
        )

        assertEquals(ProvisioningStatusCopy.PaymentRequired, presentation.copy)
    }

    @Test
    fun `boot autostart clears flag when access is inactive`() {
        val decision = resolveBootAutoStartAction(
            startedByUser = true,
            snapshot = ProvisioningSnapshot(
                state = ProvisioningState.Expired,
                subscriptionStatus = RemoteSubscriptionStatus.PAYMENT_REQUIRED,
            ),
            refreshFailed = false,
        )

        assertEquals(BootAutoStartAction.SkipClearFlag, decision)
    }

    @Test
    fun `anonymous session reset requires entitlement stop`() {
        val snapshot = ProvisioningSnapshot(state = ProvisioningState.Anonymous)

        assertTrue(requiresEntitlementStop(snapshot))
    }

    @Test
    fun `expired subscription requires entitlement stop`() {
        val snapshot = ProvisioningSnapshot(state = ProvisioningState.Expired)

        assertTrue(requiresEntitlementStop(snapshot))
    }

    @Test
    fun `active access does not require entitlement stop`() {
        assertFalse(requiresEntitlementStop(ProvisioningSnapshot(state = ProvisioningState.TrialActive)))
        assertFalse(requiresEntitlementStop(ProvisioningSnapshot(state = ProvisioningState.PaidActive)))
    }

    @Test
    fun `boot autostart clears flag when session is reset`() {
        val decision = resolveBootAutoStartAction(
            startedByUser = true,
            snapshot = ProvisioningSnapshot(state = ProvisioningState.Anonymous),
            refreshFailed = false,
        )

        assertEquals(BootAutoStartAction.SkipClearFlag, decision)
    }

    @Test
    fun `simple apps route is all apps when per app proxy is disabled`() {
        val state = resolveSimpleAppsRouteState(
            perAppProxyEnabled = false,
            selectedAppsCount = 7,
            effectivePerAppProxyMode = 1,
        )

        assertEquals(7, state.selectedAppsCount)
        assertEquals(SimpleAppsRouteMode.AllApps, state.routeMode)
    }

    @Test
    fun `simple apps route is all apps when selection is empty`() {
        val state = resolveSimpleAppsRouteState(
            perAppProxyEnabled = true,
            selectedAppsCount = 0,
            effectivePerAppProxyMode = 1,
        )

        assertEquals(0, state.selectedAppsCount)
        assertEquals(SimpleAppsRouteMode.AllApps, state.routeMode)
    }

    @Test
    fun `simple apps route is only selected for include mode`() {
        val state = resolveSimpleAppsRouteState(
            perAppProxyEnabled = true,
            selectedAppsCount = 3,
            effectivePerAppProxyMode = 2,
        )

        assertEquals(3, state.selectedAppsCount)
        assertEquals(SimpleAppsRouteMode.OnlySelected, state.routeMode)
    }

    @Test
    fun `simple apps route is bypass selected for exclude mode`() {
        val state = resolveSimpleAppsRouteState(
            perAppProxyEnabled = true,
            selectedAppsCount = 2,
            effectivePerAppProxyMode = 1,
        )

        assertEquals(2, state.selectedAppsCount)
        assertEquals(SimpleAppsRouteMode.BypassSelected, state.routeMode)
    }
}
