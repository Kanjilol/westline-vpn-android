package io.nekohasekai.sfa.compose.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.compose.screen.billing.BillingPlansRoute
import io.nekohasekai.sfa.compose.screen.billing.SubscriptionManagementRoute
import io.nekohasekai.sfa.compose.screen.settings.FamilyAccessScreen
import io.nekohasekai.sfa.compose.screen.configuration.NewProfileScreen
import io.nekohasekai.sfa.compose.screen.connections.ConnectionDetailsRoute
import io.nekohasekai.sfa.compose.screen.connections.ConnectionsPage
import io.nekohasekai.sfa.compose.screen.connections.ConnectionsViewModel
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardScreen
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardViewModel
import io.nekohasekai.sfa.compose.screen.dashboard.GroupsCard
import io.nekohasekai.sfa.compose.screen.dashboard.RestoreOnlyDashboardScreen
import io.nekohasekai.sfa.compose.screen.dashboard.SimpleAccessLoadingScreen
import io.nekohasekai.sfa.compose.screen.dashboard.SimpleDashboardScreen
import io.nekohasekai.sfa.compose.screen.dashboard.groups.GroupsViewModel
import io.nekohasekai.sfa.compose.screen.log.HookLogScreen
import io.nekohasekai.sfa.compose.screen.log.LogScreen
import io.nekohasekai.sfa.compose.screen.log.LogViewModel
import io.nekohasekai.sfa.compose.screen.privilegesettings.PrivilegeSettingsManageScreen
import io.nekohasekai.sfa.compose.screen.profile.EditProfileRoute
import io.nekohasekai.sfa.compose.screen.profileoverride.PerAppProxyScreen
import io.nekohasekai.sfa.compose.screen.profileoverride.SimplePerAppProxyScreen
import io.nekohasekai.sfa.compose.screen.settings.AppSettingsScreen
import io.nekohasekai.sfa.compose.screen.settings.CoreSettingsScreen
import io.nekohasekai.sfa.compose.screen.settings.FDroidMirrorScreen
import io.nekohasekai.sfa.compose.screen.settings.PrivilegeSettingsScreen
import io.nekohasekai.sfa.compose.screen.settings.ProfileOverrideScreen
import io.nekohasekai.sfa.compose.screen.settings.ServiceSettingsScreen
import io.nekohasekai.sfa.compose.screen.settings.SimpleAboutScreen
import io.nekohasekai.sfa.compose.screen.settings.SettingsScreen
import io.nekohasekai.sfa.constant.Status

private val slideInFromRight: AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.EnterTransition = {
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300))
}

private val slideOutToRight: AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.ExitTransition = {
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300))
}

private val slideInFromLeft: AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.EnterTransition = {
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300))
}

private val slideOutToLeft: AnimatedContentTransitionScope<*>.() -> androidx.compose.animation.ExitTransition = {
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300))
}

@Composable
fun SFANavHost(
    navController: NavHostController,
    serviceStatus: Status = Status.Stopped,
    showStartFab: Boolean = false,
    showStatusBar: Boolean = false,
    advancedModeEnabled: Boolean = false,
    newProfileArgs: NewProfileArgs = NewProfileArgs(),
    onClearNewProfileArgs: () -> Unit = {},
    onOpenNewProfile: (NewProfileArgs) -> Unit = {},
    onStartService: () -> Unit = {},
    onToggleService: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLocations: () -> Unit = {},
    onAdvancedModeChange: (Boolean) -> Unit = {},
    dashboardViewModel: DashboardViewModel? = null,
    logViewModel: LogViewModel? = null,
    groupsViewModel: GroupsViewModel? = null,
    connectionsViewModel: ConnectionsViewModel? = null,
    modifier: Modifier = Modifier,
) {
    val effectiveAdvancedModeEnabled = AdvancedModePolicy.coerce(advancedModeEnabled)

    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route,
        modifier = modifier,
    ) {
        composable(Screen.Dashboard.route) {
            if (!effectiveAdvancedModeEnabled && BuildConfig.RESTORE_ONLY_VARIANT && dashboardViewModel != null) {
                LaunchedEffect(dashboardViewModel) {
                    dashboardViewModel.refreshSimpleDashboardSettings()
                }
                val uiState = dashboardViewModel.uiState.collectAsState().value
                if (shouldShowInitialDashboardLoading(uiState)) {
                    SimpleAccessLoadingScreen()
                } else if (shouldShowRestoreOnlyDashboard(uiState)) {
                    RestoreOnlyDashboardScreen(
                        uiState = uiState,
                        onOpenSettings = onOpenSettings,
                        onRestoreCompleted = dashboardViewModel::onAccessRestored,
                        onRestoreDiscountPromoChanged = dashboardViewModel::updateRestoreDiscountPromoCode,
                        onApplyRestoreDiscountPromo = dashboardViewModel::applyRestoreDiscountPromoAndContinue,
                        onSkipRestoreDiscountPromo = dashboardViewModel::skipRestoreDiscountPromoAndContinue,
                    )
                } else {
                    SimpleDashboardScreen(
                        serviceStatus = serviceStatus,
                        uiState = uiState,
                        onPrimaryAction = dashboardViewModel::handlePrimaryAction,
                        onProfileSelected = dashboardViewModel::selectProfile,
                        onOpenApps = { navController.navigate(Screen.Apps.route) },
                        onOpenLocations = onOpenLocations,
                        onOpenSettings = onOpenSettings,
                        onDeleteCurrentProfile = {
                            uiState.profiles.firstOrNull { profile -> profile.id == uiState.selectedProfileId }?.let {
                                dashboardViewModel.deleteProfile(it)
                            }
                        },
                        onReferralPromoChanged = dashboardViewModel::updateReferralPromoCode,
                        onApplyReferralPromo = dashboardViewModel::applyReferralPromoAndStartTrial,
                        onSkipReferralPromo = dashboardViewModel::skipReferralPromoAndStartTrial,
                        onDismissReferralPromo = dashboardViewModel::dismissReferralPromoDialog,
                    )
                }
            } else if (!effectiveAdvancedModeEnabled && dashboardViewModel != null) {
                LaunchedEffect(dashboardViewModel) {
                    dashboardViewModel.refreshSimpleDashboardSettings()
                }
                val uiState = dashboardViewModel.uiState.collectAsState().value
                if (shouldShowInitialDashboardLoading(uiState)) {
                    SimpleAccessLoadingScreen()
                } else {
                    SimpleDashboardScreen(
                        serviceStatus = serviceStatus,
                        uiState = uiState,
                        onPrimaryAction = dashboardViewModel::handlePrimaryAction,
                        onProfileSelected = dashboardViewModel::selectProfile,
                        onOpenApps = { navController.navigate(Screen.Apps.route) },
                        onOpenLocations = onOpenLocations,
                        onOpenSettings = onOpenSettings,
                        onDeleteCurrentProfile = {
                            uiState.profiles.firstOrNull { profile -> profile.id == uiState.selectedProfileId }?.let {
                                dashboardViewModel.deleteProfile(it)
                            }
                        },
                        onReferralPromoChanged = dashboardViewModel::updateReferralPromoCode,
                        onApplyReferralPromo = dashboardViewModel::applyReferralPromoAndStartTrial,
                        onSkipReferralPromo = dashboardViewModel::skipReferralPromoAndStartTrial,
                        onDismissReferralPromo = dashboardViewModel::dismissReferralPromoDialog,
                    )
                }
            } else if (dashboardViewModel != null) {
                DashboardScreen(
                    serviceStatus = serviceStatus,
                    showStartFab = showStartFab,
                    showStatusBar = showStatusBar,
                    onOpenNewProfile = onOpenNewProfile,
                    viewModel = dashboardViewModel,
                )
            } else {
                DashboardScreen(
                    serviceStatus = serviceStatus,
                    showStartFab = showStartFab,
                    showStatusBar = showStatusBar,
                    onOpenNewProfile = onOpenNewProfile,
                )
            }
        }

        composable(Screen.Apps.route) {
            SimplePerAppProxyScreen(
                serviceStatus = serviceStatus,
                onBack = { navController.navigateUp() },
                onOpenSettings = onOpenSettings,
            )
        }

        composable(Screen.Log.route) {
            AdvancedRouteGate(navController) {
                if (logViewModel != null) {
                    LogScreen(
                        serviceStatus = serviceStatus,
                        showStartFab = showStartFab,
                        showStatusBar = showStatusBar,
                        viewModel = logViewModel,
                    )
                } else {
                    LogScreen(
                        serviceStatus = serviceStatus,
                        showStartFab = showStartFab,
                        showStatusBar = showStatusBar,
                    )
                }
            }
        }

        composable(Screen.Groups.route) {
            AdvancedRouteGate(navController) {
                if (groupsViewModel != null) {
                    GroupsCard(
                        serviceStatus = serviceStatus,
                        viewModel = groupsViewModel,
                        showTopBar = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    GroupsCard(
                        serviceStatus = serviceStatus,
                        showTopBar = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        composable(Screen.Connections.route) {
            AdvancedRouteGate(navController) {
                if (connectionsViewModel != null) {
                    ConnectionsPage(
                        serviceStatus = serviceStatus,
                        viewModel = connectionsViewModel,
                        showTitle = false,
                        showTopBar = true,
                        onConnectionClick = { connectionId ->
                            navController.navigate("connections/detail/${Uri.encode(connectionId)}")
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ConnectionsPage(
                        serviceStatus = serviceStatus,
                        showTitle = false,
                        showTopBar = true,
                        onConnectionClick = { connectionId ->
                            navController.navigate("connections/detail/${Uri.encode(connectionId)}")
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        composable(ProfileRoutes.NewProfile) {
            DisposableEffect(Unit) {
                onDispose { onClearNewProfileArgs() }
            }
            NewProfileScreen(
                importName = newProfileArgs.importName,
                importUrl = newProfileArgs.importUrl,
                qrsData = newProfileArgs.qrsData,
                onNavigateBack = {
                    onClearNewProfileArgs()
                    navController.navigateUp()
                },
                onProfileCreated = { profileId ->
                    onClearNewProfileArgs()
                    navController.navigate(ProfileRoutes.editProfile(profileId)) {
                        popUpTo(ProfileRoutes.NewProfile) {
                            inclusive = true
                        }
                    }
                },
            )
        }

        composable(
            route = ProfileRoutes.EditProfile,
            arguments = listOf(
                navArgument("profileId") {
                    type = NavType.LongType
                },
            ),
        ) { backStackEntry ->
            val profileId = backStackEntry.arguments?.getLong("profileId") ?: -1L
            EditProfileRoute(
                profileId = profileId,
                onNavigateBack = { navController.navigateUp() },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable("connections/detail/{connectionId}") { backStackEntry ->
            AdvancedRouteGate(navController) {
                val connectionId = backStackEntry.arguments?.getString("connectionId")
                if (connectionId != null) {
                    if (connectionsViewModel != null) {
                        ConnectionDetailsRoute(
                            connectionId = connectionId,
                            serviceStatus = serviceStatus,
                            viewModel = connectionsViewModel,
                            onBack = { navController.navigateUp() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ConnectionDetailsRoute(
                            connectionId = connectionId,
                            serviceStatus = serviceStatus,
                            onBack = { navController.navigateUp() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                navController = navController,
                advancedModeEnabled = effectiveAdvancedModeEnabled,
                onAdvancedModeChange = onAdvancedModeChange,
            )
        }

        composable(
            route = Screen.BillingPlans.route,
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            BillingPlansRoute(
                serviceStatus = serviceStatus,
                onBack = { navController.navigateUp() },
            )
        }

        composable(
            route = SUBSCRIPTION_MANAGEMENT_ROUTE,
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            SubscriptionManagementRoute(
                onBack = { navController.navigateUp() },
                onOpenBilling = {
                    navController.navigate(Screen.BillingPlans.route) {
                        launchSingleTop = true
                    }
                },
            )
        }

        // Settings subscreens with slide animations
        composable(
            route = "settings/app",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                AppSettingsScreen(navController = navController)
            }
        }

        composable(
            route = SETTINGS_ABOUT_ROUTE,
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            SimpleAboutScreen(navController = navController)
        }

        composable(
            route = FAMILY_ACCESS_ROUTE,
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            FamilyAccessScreen(navController = navController)
        }

        composable(
            route = "settings/fdroid_mirror",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                FDroidMirrorScreen(navController = navController)
            }
        }

        composable(
            route = "settings/core",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToRight,
            popEnterTransition = slideInFromRight,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                CoreSettingsScreen(navController = navController)
            }
        }

        composable(
            route = "settings/service",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                ServiceSettingsScreen(navController = navController)
            }
        }

        composable(
            route = "settings/profile_override",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                ProfileOverrideScreen(navController = navController)
            }
        }

        composable(
            route = "settings/profile_override/manage",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                PerAppProxyScreen(onBack = { navController.navigateUp() })
            }
        }

        composable(
            route = "settings/privilege",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                PrivilegeSettingsScreen(navController = navController, serviceStatus = serviceStatus)
            }
        }

        composable(
            route = "settings/privilege/manage",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                PrivilegeSettingsManageScreen(onBack = { navController.navigateUp() })
            }
        }

        composable(
            route = "settings/privilege/logs",
            enterTransition = slideInFromRight,
            exitTransition = slideOutToLeft,
            popEnterTransition = slideInFromLeft,
            popExitTransition = slideOutToRight,
        ) {
            AdvancedRouteGate(navController) {
                HookLogScreen(onBack = { navController.navigateUp() })
            }
        }
    }
}

@Composable
private fun AdvancedRouteGate(
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    if (AdvancedModePolicy.isAvailable) {
        content()
    } else {
        LaunchedEffect(Unit) {
            navController.navigate(Screen.Settings.route) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
    }
}

internal fun shouldShowInitialDashboardLoading(
    uiState: io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState,
): Boolean = !uiState.initialAccessCheckComplete

internal fun shouldShowRestoreOnlyDashboard(uiState: io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState): Boolean =
    if (shouldShowInitialDashboardLoading(uiState)) {
        false
    } else {
        when (uiState.provisioningState) {
            io.nekohasekai.sfa.provisioning.ProvisioningState.Anonymous,
            io.nekohasekai.sfa.provisioning.ProvisioningState.Restoring,
            io.nekohasekai.sfa.provisioning.ProvisioningState.Error,
            -> true

            io.nekohasekai.sfa.provisioning.ProvisioningState.TrialActive,
            io.nekohasekai.sfa.provisioning.ProvisioningState.PaidActive,
            -> uiState.selectedProfileId == -1L || uiState.showRestoreDiscountPromoDialog

            else -> false
        }
    }
