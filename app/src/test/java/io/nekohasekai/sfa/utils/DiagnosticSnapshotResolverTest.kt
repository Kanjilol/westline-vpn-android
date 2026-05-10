package io.nekohasekai.sfa.utils

import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticSnapshotResolverTest {
    @Test
    fun `uses fresh snapshot for support report when refresh succeeds`() {
        val initial = ProvisioningSnapshot()
        val refreshed = ProvisioningSnapshot(
            state = ProvisioningState.PaidActive,
            subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
            accountId = "acc_live",
        )

        val resolved = kotlinx.coroutines.runBlocking {
            DiagnosticSnapshotResolver.resolveForReport(
                initialSnapshot = initial,
                initialProvisioningError = null,
                refreshSnapshot = { refreshed },
                loadSnapshot = { error("load should not be used") },
            )
        }

        assertEquals(refreshed, resolved.snapshot)
        assertEquals(null, resolved.provisioningError)
    }

    @Test
    fun `keeps persisted active snapshot and adds degraded note when refresh fails`() {
        val fallback = ProvisioningSnapshot(
            state = ProvisioningState.PaidActive,
            subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
            accountId = "acc_persisted",
        )

        val resolved = kotlinx.coroutines.runBlocking {
            DiagnosticSnapshotResolver.resolveForReport(
                initialSnapshot = ProvisioningSnapshot(),
                initialProvisioningError = null,
                refreshSnapshot = { throw IllegalStateException("timeout") },
                loadSnapshot = { fallback },
                mapRefreshError = { "Could not refresh right now" },
            )
        }

        assertEquals(fallback, resolved.snapshot)
        assertEquals("Could not refresh right now", resolved.provisioningError)
    }
}
