package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.provisioning.ProvisioningState

internal enum class SimpleDashboardHeroState {
    Ready,
    Connecting,
    Connected,
    Disconnecting,
    Blocked,
}

internal fun resolveSimpleDashboardHeroState(
    serviceStatus: Status,
    provisioningState: ProvisioningState,
): SimpleDashboardHeroState = when {
    provisioningState == ProvisioningState.Expired -> SimpleDashboardHeroState.Blocked
    serviceStatus == Status.Started -> SimpleDashboardHeroState.Connected
    serviceStatus == Status.Starting ||
        provisioningState == ProvisioningState.Provisioning ||
        provisioningState == ProvisioningState.Restoring -> SimpleDashboardHeroState.Connecting

    serviceStatus == Status.Stopping -> SimpleDashboardHeroState.Disconnecting
    else -> SimpleDashboardHeroState.Ready
}
