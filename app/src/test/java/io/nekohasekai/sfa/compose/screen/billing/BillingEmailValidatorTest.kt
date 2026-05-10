package io.nekohasekai.sfa.compose.screen.billing

import io.nekohasekai.sfa.provisioning.CheckoutKind
import io.nekohasekai.sfa.provisioning.CheckoutProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingEmailValidatorTest {

    @Test
    fun `freekassa card requires email because it uses api checkout`() {
        assertTrue(BillingEmailValidator.requiresPayerEmail("freekassa_card"))
        assertEquals(
            "user@example.com",
            BillingEmailValidator.checkoutPayerEmail("freekassa_card", "  user@example.com  "),
        )
    }

    @Test
    fun `freekassa sbp does not require email because provider asks it`() {
        assertFalse(BillingEmailValidator.requiresPayerEmail("freekassa_sbp"))
        assertNull(BillingEmailValidator.checkoutPayerEmail("freekassa_sbp", "user@example.com"))
    }

    @Test
    fun `auto renew requires email even when current provider would not require it`() {
        assertTrue(BillingEmailValidator.requiresPayerEmail("freekassa_sbp", autoRenewEnabled = true))
        assertEquals(
            "user@example.com",
            BillingEmailValidator.checkoutPayerEmail(
                providerId = "freekassa_sbp",
                email = "  user@example.com  ",
                autoRenewEnabled = true,
            ),
        )
    }

    @Test
    fun `auto renew feature flag keeps all providers visible while disabled`() {
        val state = BillingPlansUiState(
            autoRenewEnabled = true,
            providers = listOf(
                CheckoutProvider("freekassa_sbp", "СБП", CheckoutKind.URL),
                CheckoutProvider("freekassa_card", "Банковская карта", CheckoutKind.URL),
            ),
        )

        assertFalse(AutoRenewFeatureEnabled)
        assertEquals(listOf("freekassa_sbp", "freekassa_card"), state.visibleProviders.map { it.provider })
        assertFalse(state.effectiveAutoRenewEnabled)
    }

    @Test
    fun `auto renew block is hidden when sbp provider is selected`() {
        val state = BillingPlansUiState(
            selectedProviderId = "freekassa_sbp",
            providers = listOf(
                CheckoutProvider("freekassa_sbp", "СБП", CheckoutKind.URL),
                CheckoutProvider("freekassa_card", "Банковская карта", CheckoutKind.URL),
            ),
        )

        assertFalse(state.canShowAutoRenew)
    }

    @Test
    fun `auto renew block is hidden while feature flag is disabled even for card`() {
        val state = BillingPlansUiState(
            selectedProviderId = "freekassa_card",
            providers = listOf(
                CheckoutProvider("freekassa_sbp", "СБП", CheckoutKind.URL),
                CheckoutProvider("freekassa_card", "Банковская карта", CheckoutKind.URL),
            ),
        )

        assertFalse(state.canShowAutoRenew)
    }

    @Test
    fun `unknown provider does not send stored email`() {
        assertNull(BillingEmailValidator.checkoutPayerEmail("unknown_provider", "user@example.com"))
    }
}
