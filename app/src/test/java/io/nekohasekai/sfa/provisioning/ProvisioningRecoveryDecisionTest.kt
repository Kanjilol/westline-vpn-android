package io.nekohasekai.sfa.provisioning

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvisioningRecoveryDecisionTest {
    @Test
    fun `fast recovery path requires same code and active session token`() {
        assertTrue(
            shouldAttemptSessionRepair(
                normalizedCode = "SBOX-AAAA-BBBB-CCCC",
                currentRecoveryCode = "SBOX-AAAA-BBBB-CCCC",
                hasSessionToken = true,
            ),
        )
        assertFalse(
            shouldAttemptSessionRepair(
                normalizedCode = "SBOX-AAAA-BBBB-CCCC",
                currentRecoveryCode = "SBOX-AAAA-BBBB-CCCC",
                hasSessionToken = false,
            ),
        )
    }
}
