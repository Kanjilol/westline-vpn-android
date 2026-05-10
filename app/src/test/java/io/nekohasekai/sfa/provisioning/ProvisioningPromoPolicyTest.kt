package io.nekohasekai.sfa.provisioning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvisioningPromoPolicyTest {
    @Test
    fun `promo code input is normalized like backend expects`() {
        assertEquals("WLTEST10", normalizePromoCodeInput("  wl-test 10  "))
    }

    @Test
    fun `restore prompt is shown only when backend allows promo for this account`() {
        assertTrue(
            shouldShowDiscountPromoPrompt(
                canUseDiscountPromoCode = true,
                accountId = "acc_1",
                skippedAccountIds = emptySet(),
            ),
        )
        assertFalse(
            shouldShowDiscountPromoPrompt(
                canUseDiscountPromoCode = false,
                accountId = "acc_1",
                skippedAccountIds = emptySet(),
            ),
        )
        assertFalse(
            shouldShowDiscountPromoPrompt(
                canUseDiscountPromoCode = true,
                accountId = "acc_1",
                skippedAccountIds = setOf("acc_1"),
            ),
        )
    }
}
