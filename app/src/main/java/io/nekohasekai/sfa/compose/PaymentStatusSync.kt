package io.nekohasekai.sfa.compose

import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import kotlinx.coroutines.delay

internal val PAYMENT_STATUS_SYNC_DELAYS_MS = listOf(
    0L,
    400L,
    600L,
    1000L,
    1500L,
    2000L,
    2500L,
)

internal val PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS = listOf(
    0L,
    1_000L,
    2_000L,
    3_000L,
    5_000L,
    8_000L,
    13_000L,
    21_000L,
    34_000L,
)

internal suspend fun awaitPaidProvisioningSnapshot(
    refreshSnapshot: suspend () -> ProvisioningSnapshot?,
    isSuccessfulPaymentSnapshot: (ProvisioningSnapshot) -> Boolean = ::isPaidActiveSnapshot,
    waitForDelay: suspend (Long) -> Unit = { delay(it) },
    delaysMs: List<Long> = PAYMENT_STATUS_SYNC_DELAYS_MS,
): ProvisioningSnapshot? {
    var latestSnapshot: ProvisioningSnapshot? = null
    for (delayMs in delaysMs) {
        if (delayMs > 0L) {
            waitForDelay(delayMs)
        }
        latestSnapshot = refreshSnapshot()
        if (latestSnapshot?.let(isSuccessfulPaymentSnapshot) == true) {
            return latestSnapshot
        }
    }
    return latestSnapshot
}

private fun isPaidActiveSnapshot(snapshot: ProvisioningSnapshot): Boolean =
    snapshot.state == ProvisioningState.PaidActive

internal fun isPaymentReturnSuccessful(
    snapshot: ProvisioningSnapshot,
    pendingPaymentPaidUntil: Long,
): Boolean {
    val paidUntil = snapshot.paidUntil ?: return false
    return snapshot.state == ProvisioningState.PaidActive && paidUntil > pendingPaymentPaidUntil
}
