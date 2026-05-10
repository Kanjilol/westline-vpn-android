package io.nekohasekai.sfa.compose.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimplePremiumThemeScaleTest {

    @Test
    fun compactPhoneKeepsBaseScale() {
        assertEquals(1f, simplePremiumContentScale(screenWidthDp = 360f, screenHeightDp = 760f), 0.0001f)
    }

    @Test
    fun roomyPhoneGrowsTowardPreferredScale() {
        val scale = simplePremiumContentScale(screenWidthDp = 411f, screenHeightDp = 914f)

        assertTrue(scale > 1.06f)
        assertTrue(scale < 1.08f)
    }

    @Test
    fun largePhoneScaleIsCapped() {
        assertEquals(1.08f, simplePremiumContentScale(screenWidthDp = 430f, screenHeightDp = 920f), 0.0001f)
    }

    @Test
    fun landscapeDoesNotGrowContent() {
        assertEquals(1f, simplePremiumContentScale(screenWidthDp = 640f, screenHeightDp = 360f), 0.0001f)
    }
}
