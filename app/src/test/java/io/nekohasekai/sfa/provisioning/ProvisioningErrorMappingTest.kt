package io.nekohasekai.sfa.provisioning

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvisioningErrorMappingTest {
    @Test
    fun `restore access code not found is recognized as user-facing restore error`() {
        assertTrue(
            ProvisioningRepository.isAccessCodeNotFoundError(
                message = "Access code not found",
                context = ProvisioningRepository.ErrorContext.Restore,
            ),
        )
    }

    @Test
    fun `access code not found is not reused for unrelated contexts`() {
        assertFalse(
            ProvisioningRepository.isAccessCodeNotFoundError(
                message = "Access code not found",
                context = ProvisioningRepository.ErrorContext.Refresh,
            ),
        )
    }
}
