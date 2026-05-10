package io.nekohasekai.sfa.compose.screen.profileoverride

import io.nekohasekai.sfa.database.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimplePerAppProxyViewModelTest {
    @Test
    fun `first simple apps migration forces via vpn mode`() {
        val result =
            resolveSimplePerAppProxyMigration(
                migrated = false,
                savedSettingsMode = Settings.PER_APP_PROXY_EXCLUDE,
            )

        assertEquals(SimplePerAppProxyRouteMode.ViaVpn, result.routeMode)
        assertTrue(result.shouldPersist)
    }

    @Test
    fun `migrated direct mode stays direct`() {
        val result =
            resolveSimplePerAppProxyMigration(
                migrated = true,
                savedSettingsMode = Settings.PER_APP_PROXY_EXCLUDE,
            )

        assertEquals(SimplePerAppProxyRouteMode.Direct, result.routeMode)
        assertFalse(result.shouldPersist)
    }

    @Test
    fun `invalid saved mode is normalized to via vpn`() {
        val result =
            resolveSimplePerAppProxyMigration(
                migrated = true,
                savedSettingsMode = Settings.PER_APP_PROXY_DISABLED,
            )

        assertEquals(SimplePerAppProxyRouteMode.ViaVpn, result.routeMode)
        assertTrue(result.shouldPersist)
    }

    @Test
    fun `route mode converts to settings value`() {
        assertEquals(
            Settings.PER_APP_PROXY_INCLUDE,
            SimplePerAppProxyRouteMode.ViaVpn.toSettingsMode(),
        )
        assertEquals(
            Settings.PER_APP_PROXY_EXCLUDE,
            SimplePerAppProxyRouteMode.Direct.toSettingsMode(),
        )
    }

    @Test
    fun `saved selection keeps only installed apps`() {
        val selected =
            filterSimplePerAppProxySelection(
                savedPackageNames = setOf("org.telegram.messenger", "missing.package"),
                installedPackageNames = setOf("org.telegram.messenger", "com.android.chrome"),
            )

        assertEquals(setOf("org.telegram.messenger"), selected)
    }

    @Test
    fun `selecting app adds it to selected set`() {
        val selected =
            resolveSimplePerAppProxySelection(
                currentPackageNames = setOf("com.android.chrome"),
                packageName = "org.telegram.messenger",
                selected = true,
            )

        assertEquals(setOf("com.android.chrome", "org.telegram.messenger"), selected)
    }

    @Test
    fun `deselecting app removes it from selected set`() {
        val selected =
            resolveSimplePerAppProxySelection(
                currentPackageNames = setOf("com.android.chrome", "org.telegram.messenger"),
                packageName = "org.telegram.messenger",
                selected = false,
            )

        assertEquals(setOf("com.android.chrome"), selected)
    }

    @Test
    fun `per app proxy is enabled only with non-empty selection`() {
        assertFalse(resolveSimplePerAppProxyEnabled(emptySet()))
        assertTrue(resolveSimplePerAppProxyEnabled(setOf("org.telegram.messenger")))
    }
}
