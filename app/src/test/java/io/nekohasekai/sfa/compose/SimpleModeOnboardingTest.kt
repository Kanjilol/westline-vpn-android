package io.nekohasekai.sfa.compose

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeOnboardingTest {
    @Test
    fun `shows quick import only for first empty install`() {
        assertTrue(
            SimpleModeOnboarding.shouldShowQuickImportPrompt(
                quickImportPrompted = false,
                hasProfiles = false,
            ),
        )
        assertFalse(
            SimpleModeOnboarding.shouldShowQuickImportPrompt(
                quickImportPrompted = true,
                hasProfiles = false,
            ),
        )
        assertFalse(
            SimpleModeOnboarding.shouldShowQuickImportPrompt(
                quickImportPrompted = false,
                hasProfiles = true,
            ),
        )
    }
}
