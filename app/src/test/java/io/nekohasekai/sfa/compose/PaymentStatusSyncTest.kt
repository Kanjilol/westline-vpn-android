package io.nekohasekai.sfa.compose

import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentStatusSyncTest {
    @Test
    fun `delayed activation waits long enough to observe paid state`() {
        var attempts = 0
        val snapshot = kotlinx.coroutines.runBlocking {
            awaitPaidProvisioningSnapshot(
                refreshSnapshot = {
                    attempts += 1
                    if (attempts < 4) {
                        ProvisioningSnapshot(state = ProvisioningState.Expired)
                    } else {
                        ProvisioningSnapshot(state = ProvisioningState.PaidActive)
                    }
                },
                waitForDelay = {},
            )
        }

        assertEquals(ProvisioningState.PaidActive, snapshot?.state)
        assertTrue(PAYMENT_STATUS_SYNC_DELAYS_MS.sum() >= 8_000L)
    }

    @Test
    fun `payment return waits long enough for delayed provider confirmation`() {
        var attempts = 0
        val previousPaidUntil = 1_000L
        val snapshot = kotlinx.coroutines.runBlocking {
            awaitPaidProvisioningSnapshot(
                refreshSnapshot = {
                    attempts += 1
                    if (attempts < PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS.size) {
                        ProvisioningSnapshot(state = ProvisioningState.Expired)
                    } else {
                        ProvisioningSnapshot(
                            state = ProvisioningState.PaidActive,
                            paidUntil = previousPaidUntil + 1L,
                        )
                    }
                },
                isSuccessfulPaymentSnapshot = {
                    isPaymentReturnSuccessful(it, previousPaidUntil)
                },
                waitForDelay = {},
                delaysMs = PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS,
            )
        }

        assertEquals(previousPaidUntil + 1L, snapshot?.paidUntil)
        assertTrue(PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS.sum() >= 60_000L)
    }

    @Test
    fun `payment return is successful only when paid period increases`() {
        val previousPaidUntil = 1_000L

        assertTrue(
            isPaymentReturnSuccessful(
                ProvisioningSnapshot(
                    state = ProvisioningState.PaidActive,
                    paidUntil = previousPaidUntil + 1L,
                ),
                pendingPaymentPaidUntil = previousPaidUntil,
            ),
        )
    }

    @Test
    fun `existing paid access is not treated as a new successful payment`() {
        val previousPaidUntil = 1_000L

        assertEquals(
            false,
            isPaymentReturnSuccessful(
                ProvisioningSnapshot(
                    state = ProvisioningState.PaidActive,
                    paidUntil = previousPaidUntil,
                ),
                pendingPaymentPaidUntil = previousPaidUntil,
            ),
        )
    }

    @Test
    fun `await keeps waiting when paid state has old paid until`() {
        var attempts = 0
        val previousPaidUntil = 1_000L
        val snapshot = kotlinx.coroutines.runBlocking {
            awaitPaidProvisioningSnapshot(
                refreshSnapshot = {
                    attempts += 1
                    if (attempts < 3) {
                        ProvisioningSnapshot(state = ProvisioningState.PaidActive, paidUntil = previousPaidUntil)
                    } else {
                        ProvisioningSnapshot(state = ProvisioningState.PaidActive, paidUntil = previousPaidUntil + 1L)
                    }
                },
                isSuccessfulPaymentSnapshot = {
                    isPaymentReturnSuccessful(it, previousPaidUntil)
                },
                waitForDelay = {},
            )
        }

        assertEquals(previousPaidUntil + 1L, snapshot?.paidUntil)
    }
}
