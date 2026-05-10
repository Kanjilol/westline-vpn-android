package io.nekohasekai.sfa.compose.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.ui.graphics.vector.ImageVector
import io.nekohasekai.sfa.R

sealed class Screen(val route: String, @StringRes val titleRes: Int, val icon: ImageVector) {
    object Dashboard : Screen(
        route = "dashboard",
        titleRes = R.string.title_dashboard,
        icon = Icons.Default.Dashboard,
    )

    object Log : Screen(
        route = "log",
        titleRes = R.string.title_log,
        icon = Icons.AutoMirrored.Default.TextSnippet,
    )

    object Apps : Screen(
        route = "apps",
        titleRes = R.string.title_apps,
        icon = Icons.Default.Apps,
    )

    object Groups : Screen(
        route = "groups",
        titleRes = R.string.title_groups,
        icon = Icons.Default.Folder,
    )

    object Connections : Screen(
        route = "connections",
        titleRes = R.string.title_connections,
        icon = Icons.Default.SwapVert,
    )

    object Settings : Screen(
        route = "settings",
        titleRes = R.string.title_settings,
        icon = Icons.Default.Settings,
    )

    object BillingPlans : Screen(
        route = "billing/plans",
        titleRes = R.string.simple_paywall_title,
        icon = Icons.Default.Settings,
    )
}

fun bottomNavigationScreens(advancedModeEnabled: Boolean): List<Screen> = if (AdvancedModePolicy.coerce(advancedModeEnabled)) {
    listOf(
        Screen.Dashboard,
        Screen.Log,
        Screen.Settings,
    )
} else {
    listOf(
        Screen.Dashboard,
        Screen.Apps,
        Screen.Settings,
    )
}

const val SETTINGS_ABOUT_ROUTE = "settings/about"
const val FAMILY_ACCESS_ROUTE = "settings/family"
const val SUBSCRIPTION_MANAGEMENT_ROUTE = "billing/subscription"
