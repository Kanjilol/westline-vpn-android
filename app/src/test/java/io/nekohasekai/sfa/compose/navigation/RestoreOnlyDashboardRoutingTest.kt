package io.nekohasekai.sfa.compose.navigation

import io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState
import io.nekohasekai.sfa.provisioning.ProvisioningState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreOnlyDashboardRoutingTest {
    @Test
    fun `initial loading is shown until provisioning and profiles finish first load`() {
        assertTrue(
            shouldShowInitialDashboardLoading(
                DashboardUiState(
                    initialProvisioningLoaded = false,
                    initialProfilesLoaded = true,
                ),
            ),
        )
        assertTrue(
            shouldShowInitialDashboardLoading(
                DashboardUiState(
                    initialProvisioningLoaded = true,
                    initialProfilesLoaded = false,
                ),
            ),
        )
        assertFalse(shouldShowInitialDashboardLoading(loadedState()))
    }

    @Test
    fun `restore-only dashboard is hidden during initial loading`() {
        assertFalse(
            shouldShowRestoreOnlyDashboard(
                DashboardUiState(
                    provisioningState = ProvisioningState.Anonymous,
                    initialProvisioningLoaded = false,
                    initialProfilesLoaded = true,
                ),
            ),
        )
        assertFalse(
            shouldShowRestoreOnlyDashboard(
                DashboardUiState(
                    provisioningState = ProvisioningState.PaidActive,
                    selectedProfileId = -1L,
                    initialProvisioningLoaded = true,
                    initialProfilesLoaded = false,
                ),
            ),
        )
    }

    @Test
    fun `restore-only dashboard is shown for anonymous restoring and error states`() {
        assertTrue(
            shouldShowRestoreOnlyDashboard(
                loadedState(provisioningState = ProvisioningState.Anonymous),
            ),
        )
        assertTrue(
            shouldShowRestoreOnlyDashboard(
                loadedState(provisioningState = ProvisioningState.Restoring),
            ),
        )
        assertTrue(
            shouldShowRestoreOnlyDashboard(
                loadedState(provisioningState = ProvisioningState.Error),
            ),
        )
    }

    @Test
    fun `restore-only dashboard stays when active access has no selected profile after loading`() {
        assertTrue(
            shouldShowRestoreOnlyDashboard(
                loadedState(
                    provisioningState = ProvisioningState.PaidActive,
                    selectedProfileId = -1L,
                ),
            ),
        )
    }

    @Test
    fun `ordinary dashboard is shown after restore when profile is ready`() {
        assertFalse(
            shouldShowRestoreOnlyDashboard(
                loadedState(
                    provisioningState = ProvisioningState.PaidActive,
                    selectedProfileId = 42L,
                ),
            ),
        )
    }

    @Test
    fun `restore-only dashboard stays while promo prompt is open`() {
        assertTrue(
            shouldShowRestoreOnlyDashboard(
                loadedState(
                    provisioningState = ProvisioningState.PaidActive,
                    selectedProfileId = 42L,
                    showRestoreDiscountPromoDialog = true,
                ),
            ),
        )
    }

    private fun loadedState(
        provisioningState: ProvisioningState = ProvisioningState.PaidActive,
        selectedProfileId: Long = 42L,
        showRestoreDiscountPromoDialog: Boolean = false,
    ): DashboardUiState = DashboardUiState(
        provisioningState = provisioningState,
        selectedProfileId = selectedProfileId,
        showRestoreDiscountPromoDialog = showRestoreDiscountPromoDialog,
        initialProvisioningLoaded = true,
        initialProfilesLoaded = true,
    )
}
