package io.nekohasekai.sfa.provisioning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProvisioningBackendClientTest {
    @Test
    fun subscriptionManagementAcceptsNullAutoRenew() {
        val response = ProvisioningBackendClient("").parseSubscriptionManagementResponse(
            """
                {
                  "accountId": "acc_test",
                  "subscriptionStatus": "active",
                  "paidUntil": 1800000000000,
                  "priceRub": 200,
                  "canPay": true,
                  "autoRenew": null
                }
            """.trimIndent(),
        )

        assertEquals("acc_test", response.accountId)
        assertEquals(RemoteSubscriptionStatus.ACTIVE, response.subscriptionStatus)
        assertNull(response.autoRenew)
    }
}
