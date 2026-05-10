package io.nekohasekai.sfa.compose.navigation

object AdvancedModePolicy {
    const val isAvailable: Boolean = false

    private val advancedRoutes =
        setOf(
            Screen.Log.route,
            Screen.Groups.route,
            Screen.Connections.route,
            "settings/app",
            "settings/fdroid_mirror",
            "settings/core",
            "settings/service",
            "settings/profile_override",
            "settings/profile_override/manage",
            "settings/privilege",
            "settings/privilege/manage",
            "settings/privilege/logs",
        )

    private val advancedRoutePrefixes =
        listOf(
            "connections/detail/",
        )

    fun coerce(enabled: Boolean): Boolean = isAvailable && enabled

    fun isAdvancedRoute(route: String): Boolean =
        route in advancedRoutes || advancedRoutePrefixes.any { prefix -> route.startsWith(prefix) }

    fun coerceRoute(route: String): String =
        if (!isAvailable && isAdvancedRoute(route)) {
            Screen.Settings.route
        } else {
            route
        }
}
