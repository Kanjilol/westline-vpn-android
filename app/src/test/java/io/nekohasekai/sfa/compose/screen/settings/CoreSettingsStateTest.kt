package io.nekohasekai.sfa.compose.screen.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreSettingsStateTest {
    @Test
    fun `core settings state keeps deprecated warning switch enabled`() {
        val state = resolveCoreSettingsUiState(disableDeprecatedWarnings = true)

        assertTrue(state.disableDeprecatedWarnings)
    }

    @Test
    fun `core settings state keeps deprecated warning switch disabled`() {
        val state = resolveCoreSettingsUiState(disableDeprecatedWarnings = false)

        assertFalse(state.disableDeprecatedWarnings)
    }
}
