package io.nekohasekai.sfa.compose

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingCallbackStatusTest {
    @Test
    fun `successful callback statuses are accepted`() {
        assertTrue(BillingCallbackStatus.isSuccessful("paid"))
        assertTrue(BillingCallbackStatus.isSuccessful("PAID"))
        assertTrue(BillingCallbackStatus.isSuccessful("succeeded"))
    }

    @Test
    fun `non successful callback statuses do not trigger auto return`() {
        assertFalse(BillingCallbackStatus.isSuccessful(null))
        assertFalse(BillingCallbackStatus.isSuccessful(""))
        assertFalse(BillingCallbackStatus.isSuccessful("pending"))
        assertFalse(BillingCallbackStatus.isSuccessful("cancelled"))
    }
}
