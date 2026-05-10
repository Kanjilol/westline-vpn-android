package io.nekohasekai.sfa.compose

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.jeziellago.compose.markdowntext.MarkdownText
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.bg.BoxService
import io.nekohasekai.sfa.bg.NetworkAvailability
import io.nekohasekai.sfa.bg.ServiceConnection
import io.nekohasekai.sfa.bg.ServiceNotification
import io.nekohasekai.sfa.compat.WindowSizeClassCompat
import io.nekohasekai.sfa.compat.isWidthAtLeastBreakpointCompat
import io.nekohasekai.sfa.compose.base.GlobalEventBus
import io.nekohasekai.sfa.compose.base.SelectableMessageDialog
import io.nekohasekai.sfa.compose.base.UiEvent
import io.nekohasekai.sfa.compose.component.ServiceStatusBar
import io.nekohasekai.sfa.compose.component.UpdateAvailableDialog
import io.nekohasekai.sfa.compose.component.UpdateInstallDialog
import io.nekohasekai.sfa.compose.component.UptimeText
import io.nekohasekai.sfa.compose.model.Connection
import io.nekohasekai.sfa.compose.navigation.AdvancedModePolicy
import io.nekohasekai.sfa.compose.navigation.NewProfileArgs
import io.nekohasekai.sfa.compose.navigation.ProfileRoutes
import io.nekohasekai.sfa.compose.navigation.SFANavHost
import io.nekohasekai.sfa.compose.navigation.Screen
import io.nekohasekai.sfa.compose.navigation.bottomNavigationScreens
import io.nekohasekai.sfa.compose.screen.configuration.ProfileImportHandler
import io.nekohasekai.sfa.compose.screen.connections.ConnectionDetailsScreen
import io.nekohasekai.sfa.compose.screen.connections.ConnectionsPage
import io.nekohasekai.sfa.compose.screen.connections.ConnectionsViewModel
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardViewModel
import io.nekohasekai.sfa.compose.screen.dashboard.GroupsCard
import io.nekohasekai.sfa.compose.screen.dashboard.groups.GroupsViewModel
import io.nekohasekai.sfa.compose.screen.log.LogViewModel
import io.nekohasekai.sfa.compose.theme.SFATheme
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.topbar.LocalTopBarController
import io.nekohasekai.sfa.compose.topbar.TopBarController
import io.nekohasekai.sfa.compose.topbar.TopBarEntry
import io.nekohasekai.sfa.constant.Alert
import io.nekohasekai.sfa.constant.ServiceMode
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.ktx.clipboardText
import io.nekohasekai.sfa.ktx.hasPermission
import io.nekohasekai.sfa.ktx.launchCustomTab
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.update.UpdateInstaller
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.vendor.Vendor
import io.nekohasekai.sfa.utils.StandaloneCommandClientRunner
import io.nekohasekai.sfa.utils.UserFacingRuntimeErrorMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private data class BillingCallbackPayload(
    val paymentId: String?,
    val provider: String?,
    val status: String?,
) {
    val isSuccessful: Boolean
        get() = BillingCallbackStatus.isSuccessful(status)

    companion object {
        fun fromUri(uri: Uri): BillingCallbackPayload? {
            if (!uri.scheme.equals("westlinevpn", ignoreCase = true)) {
                return null
            }
            if (!uri.host.equals("billing", ignoreCase = true)) {
                return null
            }
            val path = uri.path?.trim('/') ?: return null
            if (!path.equals("complete", ignoreCase = true)) {
                return null
            }
            return BillingCallbackPayload(
                paymentId = uri.getQueryParameter("paymentId"),
                provider = uri.getQueryParameter("provider"),
                status = uri.getQueryParameter("status"),
            )
        }
    }
}

class MainActivity :
    AppCompatActivity(),
    ServiceConnection.Callback {
    companion object {
        private const val TAG = "MainActivity"
    }

    private fun usesWestlineManagedFlow(): Boolean =
        BuildConfig.FLAVOR != "play" && BuildConfig.PROVISIONING_BASE_URL.isNotBlank()

    private val connection = ServiceConnection(this, this)
    private lateinit var dashboardViewModel: DashboardViewModel
    private var currentServiceStatus by mutableStateOf(Status.Stopped)
    private var currentAlert by mutableStateOf<Pair<Alert, String?>?>(null)
    private var showLocationPermissionDialog by mutableStateOf(false)
    private var showBackgroundLocationDialog by mutableStateOf(false)
    private var showImportProfileDialog by mutableStateOf(false)
    private var pendingImportProfile by mutableStateOf<Triple<String, String, String>?>(null)
    private var showImportLocalProfileDialog by mutableStateOf(false)
    private var pendingImportLocalProfileName by mutableStateOf<String?>(null)
    private var pendingImportLocalProfileUri by mutableStateOf<Uri?>(null)
    private var newProfileArgs by mutableStateOf(NewProfileArgs())
    private var parseImportLocalProfileJob: Job? = null
    private var pendingIntentErrorMessage by mutableStateOf<String?>(null)
    private var pendingBillingCallback by mutableStateOf<BillingCallbackPayload?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { isGranted ->
            if (Settings.dynamicNotification && !isGranted) {
                onServiceAlert(Alert.RequestNotificationPermission, null)
            } else {
                startService0()
            }
        }

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    requestBackgroundLocationPermission()
                } else {
                    startService()
                }
            }
        }

    private val backgroundLocationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                startService()
            }
        }

    private val prepareLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                startService0()
            } else {
                onServiceAlert(Alert.RequestVPNPermission, null)
            }
        }
    private val pendingNavigationRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        connection.reconnect()

        if (usesWestlineManagedFlow()) {
            Settings.quickImportPrompted = true
            if (BuildConfig.RESTORE_ONLY_VARIANT) {
                Settings.updateCheckPrompted = true
            }
            if (!Settings.checkUpdateEnabled) {
                Settings.checkUpdateEnabled = true
            }
        }

        UpdateState.loadFromCache()
        Vendor.scheduleAutoUpdate()
        if (Settings.checkUpdateEnabled || usesWestlineManagedFlow()) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val updateInfo = Vendor.checkUpdateAsync()
                    UpdateState.setUpdate(updateInfo)
                } catch (_: Exception) {
                    UpdateState.setUpdate(null)
                }
            }
        }

        handleIntent(intent)

        setContent {
            SFATheme {
                SFAApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        maybeShowPendingUpdateDialog()
    }

    private fun maybeShowPendingUpdateDialog() {
        val info = UpdateState.updateInfo.value ?: return
        if (info.versionCode <= BuildConfig.VERSION_CODE) return
        if (UpdateState.showInstallDialog.value) return
        when (UpdateState.installStatus.value) {
            UpdateState.InstallStatus.Downloading,
            UpdateState.InstallStatus.LaunchingInstaller -> return
            else -> Unit
        }
        UpdateState.requestShowDialog()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) {
            return
        }
        if (intent.categories?.contains("de.robv.android.xposed.category.MODULE_SETTINGS") == true) {
            pendingNavigationRoute.value = AdvancedModePolicy.coerceRoute("settings/privilege")
        }
        val uri = intent.data ?: return
        BillingCallbackPayload.fromUri(uri)?.let { callback ->
            pendingBillingCallback = callback
            return
        }
        if (uri.scheme == "sing-box" && uri.host == "import-remote-profile") {
            try {
                val profile = Libbox.parseRemoteProfileImportLink(uri.toString())
                pendingImportProfile = Triple(profile.name, profile.host, profile.url)
                showImportProfileDialog = true
            } catch (e: Exception) {
                pendingIntentErrorMessage = e.message ?: "Failed to parse profile link"
            }
            return
        }

        if (intent.action == Intent.ACTION_VIEW &&
            (uri.scheme == ContentResolver.SCHEME_CONTENT || uri.scheme == ContentResolver.SCHEME_FILE)
        ) {
            parseImportLocalProfileJob?.cancel()
            parseImportLocalProfileJob =
                lifecycleScope.launch(Dispatchers.IO) {
                    val importHandler = ProfileImportHandler(this@MainActivity)
                    when (val result = importHandler.parseUri(uri)) {
                        is ProfileImportHandler.UriParseResult.Success -> {
                            withContext(Dispatchers.Main) {
                                pendingImportLocalProfileName = result.name
                                pendingImportLocalProfileUri = uri
                                showImportLocalProfileDialog = true
                            }
                        }

                        is ProfileImportHandler.UriParseResult.Error -> {
                            withContext(Dispatchers.Main) {
                                pendingIntentErrorMessage = result.message
                            }
                        }
                    }
                }
        }
    }

    @SuppressLint("NewApi")
    fun startService() {
        if (!NetworkAvailability.hasUsableInternet()) {
            onServiceAlert(Alert.NoInternetConnection, null)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ServiceNotification.checkPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        startService0()
    }

    private fun startService0() {
        lifecycleScope.launch(Dispatchers.IO) {
            if (!NetworkAvailability.hasUsableInternet()) {
                withContext(Dispatchers.Main) {
                    onServiceAlert(Alert.NoInternetConnection, null)
                }
                return@launch
            }
            if (Settings.rebuildServiceMode()) {
                connection.reconnect()
            }
            if (Settings.serviceMode == ServiceMode.VPN) {
                if (prepare()) {
                    return@launch
                }
            }
            val intent = Intent(Application.application, Settings.serviceClass())
            withContext(Dispatchers.Main) {
                ContextCompat.startForegroundService(this@MainActivity, intent)
            }
            Settings.startedByUser = true
        }
    }

    private suspend fun prepare() = withContext(Dispatchers.Main) {
        try {
            val intent = VpnService.prepare(this@MainActivity)
            if (intent != null) {
                prepareLauncher.launch(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            onServiceAlert(Alert.RequestVPNPermission, e.message)
            true
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun SFAApp() {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val currentRoute = currentDestination?.route
        val scope = rememberCoroutineScope()
        val importHandler = remember { ProfileImportHandler(this@MainActivity) }

        val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
        val useNavigationRail =
            windowSizeClass.isWidthAtLeastBreakpointCompat(WindowSizeClassCompat.WIDTH_DP_MEDIUM_LOWER_BOUND)

        // Snackbar state
        val snackbarHostState = remember { SnackbarHostState() }
        var pendingPaymentResumeCheck by remember { mutableStateOf(Settings.provisioningPendingPaymentReturn) }
        val appInForeground by io.nekohasekai.sfa.utils.AppLifecycleObserver.isForeground.collectAsState()
        LaunchedEffect(Unit) {
            if (Settings.provisioningPendingPaymentReturn && Settings.provisioningPendingPaymentPaidUntil <= 0L) {
                Settings.provisioningPendingPaymentPaidUntil = Settings.provisioningPaidUntil
            }
        }

        // Groups Sheet state
        var showGroupsSheet by remember { mutableStateOf(false) }

        // Connections Sheet state
        var showConnectionsSheet by remember { mutableStateOf(false) }

        // First-run quick import state
        var showQuickImportDialog by remember { mutableStateOf(false) }
        var quickImportText by rememberSaveable { mutableStateOf("") }
        var quickImportError by remember { mutableStateOf<String?>(null) }
        var quickImportInProgress by remember { mutableStateOf(false) }
        var advancedModeEnabled by remember { mutableStateOf(false) }
        val effectiveAdvancedModeEnabled = AdvancedModePolicy.coerce(advancedModeEnabled)

        // Error dialog state for UiEvent.ShowError
        var showErrorDialog by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf("") }
        var paymentSuccessMessage by rememberSaveable { mutableStateOf<String?>(null) }
        val pendingIntentError = pendingIntentErrorMessage
        LaunchedEffect(pendingIntentError) {
            if (pendingIntentError != null) {
                errorMessage = pendingIntentError
                showErrorDialog = true
                pendingIntentErrorMessage = null
            }
        }
        LaunchedEffect(effectiveAdvancedModeEnabled, advancedModeEnabled) {
            if (advancedModeEnabled != effectiveAdvancedModeEnabled) {
                advancedModeEnabled = effectiveAdvancedModeEnabled
            }
            if (Settings.advancedModeEnabled != effectiveAdvancedModeEnabled) {
                Settings.advancedModeEnabled = effectiveAdvancedModeEnabled
            }
        }
        LaunchedEffect(Unit) {
            if (BuildConfig.RESTORE_ONLY_VARIANT || usesWestlineManagedFlow()) {
                return@LaunchedEffect
            }
            val hasProfiles =
                withContext(Dispatchers.IO) {
                    ProfileManager.list().isNotEmpty()
                }
            if (!SimpleModeOnboarding.shouldShowQuickImportPrompt(Settings.quickImportPrompted, hasProfiles)) {
                return@LaunchedEffect
            }

            val clipboardValue = clipboardText?.trim().orEmpty()
            if (clipboardValue.isNotBlank()) {
                when (withContext(Dispatchers.IO) { importHandler.parseQRCode(clipboardValue) }) {
                    is ProfileImportHandler.QRCodeParseResult.Error -> quickImportText = ""
                    else -> quickImportText = clipboardValue
                }
            }
            showQuickImportDialog = true
        }
        val topBarState = remember { mutableStateOf(emptyList<TopBarEntry>()) }
        val topBarController = remember { TopBarController(topBarState) }
        val topBarOverride = topBarState.value.lastOrNull()?.content
        val openNewProfile: (NewProfileArgs) -> Unit = { args ->
            newProfileArgs = args
            navController.navigate(ProfileRoutes.NewProfile) {
                launchSingleTop = true
            }
        }

        // Handle service alerts
        currentAlert?.let { (alertType, message) ->
            ServiceAlertDialog(
                alertType = alertType,
                message = message,
                onDismiss = { currentAlert = null },
            )
        }

        // Handle UiEvent.ShowError dialog
        if (showErrorDialog) {
            SelectableMessageDialog(
                title = stringResource(R.string.error_title),
                message = errorMessage,
                onDismiss = { showErrorDialog = false },
            )
        }

        paymentSuccessMessage?.let { message ->
            PaymentSuccessDialog(
                message = message,
                onDismiss = { paymentSuccessMessage = null },
            )
        }

        if (showQuickImportDialog) {
            val clipboardEmptyMessage = stringResource(R.string.toast_clipboard_empty)
            AlertDialog(
                onDismissRequest = {
                    if (!quickImportInProgress) {
                        Settings.quickImportPrompted = true
                        showQuickImportDialog = false
                        quickImportError = null
                    }
                },
                title = { Text(stringResource(R.string.quick_import_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.quick_import_description))
                        TextButton(
                            enabled = !quickImportInProgress,
                            onClick = {
                                val clipboardValue = clipboardText?.trim().orEmpty()
                                if (clipboardValue.isEmpty()) {
                                    quickImportError = clipboardEmptyMessage
                                } else {
                                    quickImportText = clipboardValue
                                    quickImportError = null
                                }
                            },
                        ) {
                            Text(stringResource(R.string.quick_import_use_clipboard))
                        }
                        OutlinedTextField(
                            value = quickImportText,
                            onValueChange = {
                                quickImportText = it
                                quickImportError = null
                            },
                            label = { Text(stringResource(R.string.quick_import_field_label)) },
                            placeholder = { Text(stringResource(R.string.quick_import_field_hint)) },
                            isError = quickImportError != null,
                            supportingText = {
                                quickImportError?.let { Text(it) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !quickImportInProgress,
                        onClick = {
                            val content = quickImportText.trim()
                            if (content.isEmpty()) {
                                quickImportError = getString(R.string.profile_input_required)
                                return@TextButton
                            }
                            quickImportInProgress = true
                            scope.launch {
                                when (val result = importHandler.importFromQRCode(content)) {
                                    is ProfileImportHandler.ImportResult.Success -> {
                                        Settings.quickImportPrompted = true
                                        showQuickImportDialog = false
                                        quickImportError = null
                                        quickImportInProgress = false
                                        navController.navigate(Screen.Dashboard.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                        snackbarHostState.showSnackbar(
                                            getString(
                                                R.string.quick_import_success_message,
                                                result.profile.name,
                                            ),
                                        )
                                    }

                                    is ProfileImportHandler.ImportResult.Error -> {
                                        quickImportError = result.message
                                        quickImportInProgress = false
                                    }
                                }
                            }
                        },
                    ) {
                        if (quickImportInProgress) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.import_action))
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !quickImportInProgress,
                        onClick = {
                            Settings.quickImportPrompted = true
                            showQuickImportDialog = false
                            quickImportError = null
                        },
                    ) {
                        Text(stringResource(R.string.later))
                    }
                },
            )
        }

        // Handle location permission dialogs
        if (showLocationPermissionDialog) {
            LocationPermissionDialog(onConfirm = {
                showLocationPermissionDialog = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            }, onDismiss = { showLocationPermissionDialog = false })
        }

        if (showBackgroundLocationDialog) {
            BackgroundLocationPermissionDialog(onConfirm = {
                showBackgroundLocationDialog = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    backgroundLocationPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            }, onDismiss = { showBackgroundLocationDialog = false })
        }

        // Handle import remote profile dialog
        if (showImportProfileDialog && pendingImportProfile != null) {
            val (name, host, url) = pendingImportProfile!!
            AlertDialog(
                onDismissRequest = {
                    showImportProfileDialog = false
                    pendingImportProfile = null
                },
                title = { Text(stringResource(R.string.import_remote_profile)) },
                text = { Text(stringResource(R.string.import_remote_profile_message, name, host)) },
                confirmButton = {
                    TextButton(onClick = {
                        openNewProfile(
                            NewProfileArgs(
                                importName = name,
                                importUrl = url,
                            ),
                        )
                        showImportProfileDialog = false
                        pendingImportProfile = null
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showImportProfileDialog = false
                        pendingImportProfile = null
                    }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }

        if (showImportLocalProfileDialog && pendingImportLocalProfileUri != null && pendingImportLocalProfileName != null) {
            val importName = pendingImportLocalProfileName!!
            val importUri = pendingImportLocalProfileUri!!
            AlertDialog(
                onDismissRequest = {
                    showImportLocalProfileDialog = false
                    pendingImportLocalProfileName = null
                    pendingImportLocalProfileUri = null
                },
                title = { Text(stringResource(R.string.import_profile_confirm_title)) },
                text = { Text(stringResource(R.string.import_profile_confirm_message, importName)) },
                confirmButton = {
                    TextButton(onClick = {
                        showImportLocalProfileDialog = false
                        pendingImportLocalProfileName = null
                        pendingImportLocalProfileUri = null
                        scope.launch {
                            when (val result = importHandler.importFromUri(importUri)) {
                                is ProfileImportHandler.ImportResult.Success -> {
                                    navController.navigate(ProfileRoutes.editProfile(result.profile.id)) {
                                        launchSingleTop = true
                                    }
                                }
                                is ProfileImportHandler.ImportResult.Error -> {
                                    errorMessage = result.message
                                    showErrorDialog = true
                                }
                            }
                        }
                    }) {
                        Text(stringResource(R.string.import_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showImportLocalProfileDialog = false
                        pendingImportLocalProfileName = null
                        pendingImportLocalProfileUri = null
                    }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        // Handle update check prompt dialog (shown only once on first launch)
        var showUpdateCheckPrompt by remember { mutableStateOf(false) }
        if (showUpdateCheckPrompt && !showQuickImportDialog && !BuildConfig.RESTORE_ONLY_VARIANT) {
            AlertDialog(
                onDismissRequest = {
                    Settings.updateCheckPrompted = true
                    showUpdateCheckPrompt = false
                },
                title = { Text(stringResource(R.string.check_update)) },
                text = {
                    MarkdownText(
                        markdown = stringResource(
                            if (BuildConfig.FLAVOR == "play") {
                                R.string.check_update_prompt_play
                            } else {
                                R.string.check_update_prompt_github
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        Settings.updateCheckPrompted = true
                        Settings.checkUpdateEnabled = true
                        Vendor.scheduleAutoUpdate()
                        showUpdateCheckPrompt = false
                        scope.launch(Dispatchers.IO) {
                            try {
                                val result = Vendor.checkUpdateAsync()
                                UpdateState.setUpdate(result)
                            } catch (_: Exception) {
                                UpdateState.setUpdate(null)
                            }
                        }
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        Settings.updateCheckPrompted = true
                        showUpdateCheckPrompt = false
                    }) {
                        Text(stringResource(R.string.no_thanks))
                    }
                },
            )
        }

        val updateInfo by UpdateState.updateInfo
        val showUpdateDialog by UpdateState.showUpdateDialog
        val showInstallDialog by UpdateState.showInstallDialog
        val installStatus by UpdateState.installStatus
        val downloadedBytes by UpdateState.downloadedBytes
        val totalBytes by UpdateState.totalBytes

        LaunchedEffect(updateInfo?.versionCode) {
            val info = updateInfo ?: return@LaunchedEffect
            UpdateState.requestShowDialog()
        }

        if (showUpdateDialog && updateInfo != null) {
            UpdateAvailableDialog(
                updateInfo = updateInfo!!,
                onDismiss = {
                    UpdateState.dismissUpdateDialog(markAsShown = false)
                },
                onInstall = {
                    UpdateInstaller.start(scope, this@MainActivity, updateInfo!!)
                },
            )
        }

        if (
            showInstallDialog &&
            updateInfo != null &&
            installStatus != UpdateState.InstallStatus.Idle &&
            installStatus != UpdateState.InstallStatus.WaitingUserAction &&
            installStatus != UpdateState.InstallStatus.Success
        ) {
            UpdateInstallDialog(
                updateInfo = updateInfo!!,
                installStatus = installStatus,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                onErrorDismiss = {
                    UpdateState.resetInstallFlow()
                },
            )
        }

        // Initialize the dashboard view model and store reference
        val dashboardViewModel: DashboardViewModel = viewModel()
        if (!::dashboardViewModel.isInitialized) {
            this.dashboardViewModel = dashboardViewModel
        }
        LaunchedEffect(currentServiceStatus) {
            dashboardViewModel.updateServiceStatus(currentServiceStatus)
        }
        val dashboardUiState by dashboardViewModel.uiState.collectAsState()

        val isSettingsSubScreen = currentRoute?.startsWith("settings/") == true
        val isConnectionsDetail = currentRoute?.startsWith("connections/detail") == true
        val isProfileRoute = currentRoute?.startsWith("profile/") == true
        val currentRootRoute =
            when {
                isSettingsSubScreen -> Screen.Settings.route
                currentRoute?.startsWith(Screen.Apps.route) == true -> Screen.Apps.route
                currentRoute?.startsWith(Screen.Connections.route) == true -> Screen.Connections.route
                currentRoute?.startsWith(Screen.Log.route) == true -> Screen.Log.route
                isProfileRoute -> Screen.Dashboard.route
                else -> currentRoute
            }
        val isConnectionsRoute = currentRootRoute == Screen.Connections.route
        val isGroupsRoute = currentRootRoute == Screen.Groups.route
        val isLogRoute = currentRootRoute == Screen.Log.route

        val isSubScreen = isSettingsSubScreen || isConnectionsDetail || isProfileRoute
        // Get LogViewModel instance if we're on the Log screen
        val logViewModel: LogViewModel? =
            if (isLogRoute) {
                viewModel()
            } else {
                null
            }

        val groupsViewModel: GroupsViewModel? =
            if (isGroupsRoute) {
                viewModel(
                    factory = object : ViewModelProvider.Factory {
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            @Suppress("UNCHECKED_CAST")
                            return GroupsViewModel(dashboardViewModel.commandClient) as T
                        }
                    },
                )
            } else {
                null
            }

        val connectionsViewModel: ConnectionsViewModel? =
            if (isConnectionsRoute) {
                viewModel()
            } else {
                null
            }

        val showGroupsInNav = dashboardUiState.hasGroups
        val showConnectionsInNav =
            currentServiceStatus == Status.Started || currentServiceStatus == Status.Starting
        val rootNavigationScreens = bottomNavigationScreens(effectiveAdvancedModeEnabled)

        val railScreens =
            buildList {
                add(Screen.Dashboard)
                if (effectiveAdvancedModeEnabled) {
                    if (showGroupsInNav) {
                        add(Screen.Groups)
                    }
                    if (showConnectionsInNav) {
                        add(Screen.Connections)
                    }
                    add(Screen.Log)
                } else {
                    add(Screen.Apps)
                }
                add(Screen.Settings)
            }

        val pendingRoute = pendingNavigationRoute.value
        LaunchedEffect(pendingRoute) {
            if (pendingRoute != null) {
                navController.navigate(AdvancedModePolicy.coerceRoute(pendingRoute)) {
                    launchSingleTop = true
                }
                pendingNavigationRoute.value = null
            }
        }

        val billingCallback = pendingBillingCallback
        LaunchedEffect(billingCallback) {
            val callback = billingCallback ?: return@LaunchedEffect
            pendingBillingCallback = null
            if (!callback.isSuccessful) {
                return@LaunchedEffect
            }

            navigateToDashboardAfterPayment(navController)
            paymentSuccessMessage = getString(R.string.simple_payment_success_refreshing)
            val pendingPaymentPaidUntil = Settings.provisioningPendingPaymentPaidUntil
            val activatedSnapshot = withContext(Dispatchers.IO) {
                awaitPaidProvisioningSnapshot(refreshSnapshot = {
                    runCatching { ProvisioningRepository.refreshSharedSubscriptionState(force = true) }.getOrNull()
                }, isSuccessfulPaymentSnapshot = {
                    isPaymentReturnSuccessful(it, pendingPaymentPaidUntil)
                }, delaysMs = PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS)
            }

            if (activatedSnapshot?.let { isPaymentReturnSuccessful(it, pendingPaymentPaidUntil) } == true) {
                pendingPaymentResumeCheck = false
                Settings.provisioningPendingPaymentReturn = false
                Settings.provisioningPendingPaymentPaidUntil = 0L
                paymentSuccessMessage = buildPaymentSuccessMessage(activatedSnapshot)
            } else {
                pendingPaymentResumeCheck = false
                Settings.provisioningPendingPaymentReturn = false
                Settings.provisioningPendingPaymentPaidUntil = 0L
                errorMessage = getString(R.string.simple_payment_callback_sync_failed)
                showErrorDialog = true
            }
        }

        LaunchedEffect(appInForeground, pendingPaymentResumeCheck) {
            if (!appInForeground || !pendingPaymentResumeCheck) {
                return@LaunchedEffect
            }
            val pendingPaymentPaidUntil = Settings.provisioningPendingPaymentPaidUntil
            val activatedSnapshot = withContext(Dispatchers.IO) {
                awaitPaidProvisioningSnapshot(refreshSnapshot = {
                    runCatching { ProvisioningRepository.refreshSharedSubscriptionState(force = true) }.getOrNull()
                }, isSuccessfulPaymentSnapshot = {
                    isPaymentReturnSuccessful(it, pendingPaymentPaidUntil)
                }, delaysMs = PAYMENT_RETURN_STATUS_SYNC_DELAYS_MS)
            }
            if (activatedSnapshot?.let { isPaymentReturnSuccessful(it, pendingPaymentPaidUntil) } == true) {
                pendingPaymentResumeCheck = false
                Settings.provisioningPendingPaymentReturn = false
                Settings.provisioningPendingPaymentPaidUntil = 0L
                handleSuccessfulPaymentReturn(
                    snapshot = activatedSnapshot,
                    navController = navController,
                    onPaymentSuccess = { paymentSuccessMessage = it },
                )
            } else {
                pendingPaymentResumeCheck = false
                Settings.provisioningPendingPaymentReturn = false
                Settings.provisioningPendingPaymentPaidUntil = 0L
            }
        }

        // Collect all UI events from GlobalEventBus
        LaunchedEffect(Unit) {
            GlobalEventBus.events.collect { event ->
                when (event) {
                    is UiEvent.ErrorMessage -> {
                        errorMessage = event.message
                        showErrorDialog = true
                    }

                    is UiEvent.OpenUrl -> {
                        if (navController.currentDestination?.route == Screen.BillingPlans.route) {
                            Settings.provisioningPendingPaymentPaidUntil =
                                ProvisioningRepository.sessionSnapshot.value.paidUntil ?: Settings.provisioningPaidUntil
                            pendingPaymentResumeCheck = true
                            Settings.provisioningPendingPaymentReturn = true
                        }
                        val startedAt = System.currentTimeMillis()
                        this@MainActivity.launchCustomTab(event.url)
                        Log.i(TAG, "Checkout browser launch requested in ${System.currentTimeMillis() - startedAt}ms")
                    }

                    UiEvent.OpenBillingPlans -> {
                        navController.navigate(Screen.BillingPlans.route) {
                            launchSingleTop = true
                        }
                    }

                    is UiEvent.RequestStartService -> {
                        startService()
                    }

                    is UiEvent.RequestStopService -> {
                        val binderRequested = connection.stopService()
                        Log.d(TAG, "RequestStopService received; binderRequested=$binderRequested currentServiceStatus=$currentServiceStatus")
                        io.nekohasekai.sfa.bg.BoxService.stop()
                    }

                    is UiEvent.RequestReconnectService -> {
                        connection.reconnect()
                    }

                    is UiEvent.RequestApplyServiceChanges -> {
                        applyServiceChanges()
                    }

                    is UiEvent.EditProfile -> {
                        navController.navigate(ProfileRoutes.editProfile(event.profileId)) {
                            launchSingleTop = true
                        }
                    }

                    is UiEvent.RestartToTakeEffect -> {
                        if (currentServiceStatus == Status.Started) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result =
                                    snackbarHostState.showSnackbar(
                                        message = "Restart to take effect",
                                        actionLabel = "Restart",
                                        duration = androidx.compose.material3.SnackbarDuration.Short,
                                    )
                                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            StandaloneCommandClientRunner.runCommand("reload service from snackbar") { client ->
                                                client.serviceReload()
                                            }
                                        }
                                    }.onFailure {
                                        errorMessage = UserFacingRuntimeErrorMapper.toMessage(it)
                                        showErrorDialog = true
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val topBarContent: @Composable () -> Unit = {
            topBarOverride?.invoke()
        }

        val scaffoldContent: @Composable (PaddingValues) -> Unit = { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                // Service Status Bar (shown when service is running or stopping)
                val serviceRunning =
                    currentServiceStatus == Status.Started || currentServiceStatus == Status.Starting
                val showStatusBar =
                    effectiveAdvancedModeEnabled && (serviceRunning || currentServiceStatus == Status.Stopping)
                val showStartFab =
                    effectiveAdvancedModeEnabled && !serviceRunning && dashboardUiState.selectedProfileId != -1L

                SFANavHost(
                    navController = navController,
                    serviceStatus = currentServiceStatus,
                    showStartFab = showStartFab,
                    showStatusBar = showStatusBar,
                    advancedModeEnabled = effectiveAdvancedModeEnabled,
                    newProfileArgs = newProfileArgs,
                    onClearNewProfileArgs = { newProfileArgs = NewProfileArgs() },
                    onOpenNewProfile = openNewProfile,
                    onStartService = { startService() },
                    onToggleService = { dashboardViewModel.toggleService() },
                    onOpenSettings = {
                        navController.navigate(Screen.Settings.route) {
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenLocations = { showGroupsSheet = true },
                    onAdvancedModeChange = {
                        val coerced = AdvancedModePolicy.coerce(it)
                        advancedModeEnabled = coerced
                        Settings.advancedModeEnabled = coerced
                    },
                    dashboardViewModel = dashboardViewModel,
                    logViewModel = logViewModel,
                    groupsViewModel = groupsViewModel,
                    connectionsViewModel = connectionsViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!useNavigationRail) {
                    ServiceStatusBar(
                        visible = showStatusBar && !isSubScreen,
                        serviceStatus = currentServiceStatus,
                        startTime = dashboardUiState.serviceStartTime,
                        groupsCount = dashboardUiState.groupsCount,
                        hasGroups = dashboardUiState.hasGroups,
                        onGroupsClick = { showGroupsSheet = true },
                        connectionsCount = dashboardUiState.connectionsCount,
                        onConnectionsClick = { showConnectionsSheet = true },
                        onStopClick = { dashboardViewModel.toggleService() },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                val showPadFab = useNavigationRail && !isSubScreen && (showStartFab || showStatusBar)
                if (useNavigationRail) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showPadFab,
                        enter = scaleIn(),
                        exit = scaleOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(20.dp),
                    ) {
                        val isRunning =
                            currentServiceStatus == Status.Started || currentServiceStatus == Status.Starting
                        val isStopping = currentServiceStatus == Status.Stopping
                        if (currentServiceStatus == Status.Stopped) {
                            FloatingActionButton(
                                onClick = { startService() },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.action_start),
                                )
                            }
                        } else {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    if (isRunning || isStopping) {
                                        dashboardViewModel.toggleService()
                                    } else {
                                        startService()
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector =
                                        if (isRunning || isStopping) {
                                            Icons.Default.Stop
                                        } else {
                                            Icons.Default.PlayArrow
                                        },
                                        contentDescription =
                                        if (isRunning || isStopping) {
                                            stringResource(R.string.stop)
                                        } else {
                                            stringResource(R.string.action_start)
                                        },
                                    )
                                },
                                text = {
                                    when {
                                        isRunning && dashboardUiState.serviceStartTime != null -> {
                                            UptimeText(startTime = dashboardUiState.serviceStartTime!!)
                                        }
                                        currentServiceStatus == Status.Started -> {
                                            Text(
                                                text = stringResource(R.string.status_started),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                        currentServiceStatus == Status.Starting -> {
                                            Text(
                                                text = stringResource(R.string.status_starting),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                        currentServiceStatus == Status.Stopping -> {
                                            Text(
                                                text = stringResource(R.string.status_stopping),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = stringResource(R.string.action_start),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.height(64.dp),
                            )
                        }
                    }
                } else {
                    // Start FAB (shown when service is stopped and a profile is selected)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showStartFab && !isSubScreen,
                        enter = scaleIn(),
                        exit = scaleOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    ) {
                        FloatingActionButton(
                            onClick = { startService() },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.action_start),
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalTopBarController provides topBarController) {
            if (useNavigationRail && effectiveAdvancedModeEnabled) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Surface(tonalElevation = 1.dp) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            val hasUpdate by UpdateState.hasUpdate
                            railScreens.forEach { screen ->
                                val selected = currentRootRoute == screen.route

                                NavigationRailItem(
                                    icon = {
                                        if (screen == Screen.Settings && hasUpdate) {
                                            BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                                                Icon(screen.icon, contentDescription = null)
                                            }
                                        } else {
                                            Icon(screen.icon, contentDescription = null)
                                        }
                                    },
                                    label = { Text(stringResource(screen.titleRes)) },
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = topBarContent,
                    ) { paddingValues ->
                        scaffoldContent(paddingValues)
                    }
                }
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = topBarContent,
                    bottomBar = {
                        if (effectiveAdvancedModeEnabled && !isSubScreen) {
                            val hasUpdate by UpdateState.hasUpdate
                            NavigationBar {
                                rootNavigationScreens.forEach { screen ->
                                    NavigationBarItem(
                                        icon = {
                                            if (screen == Screen.Settings && hasUpdate) {
                                                BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                                                    Icon(screen.icon, contentDescription = null)
                                                }
                                            } else {
                                                Icon(screen.icon, contentDescription = null)
                                            }
                                        },
                                        label = { Text(stringResource(screen.titleRes)) },
                                        selected =
                                        currentDestination?.hierarchy?.any {
                                            it.route == screen.route
                                        } == true,
                                        onClick = {
                                            navController.navigate(screen.route) {
                                                // Pop up to the start destination of the graph to
                                                // avoid building up a large stack of destinations
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                // Avoid multiple copies of the same destination
                                                launchSingleTop = true
                                                // Restore state when reselecting a previously selected item
                                                restoreState = true
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    },
                ) { paddingValues ->
                    scaffoldContent(paddingValues)
                }
            }
        }

        // Groups ModalBottomSheet
        if (showGroupsSheet) {
            val groupsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val groupsViewModel: GroupsViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return GroupsViewModel(dashboardViewModel.commandClient) as T
                    }
                },
            )
            val groupsUiState by groupsViewModel.uiState.collectAsState()
            val allCollapsed = groupsUiState.expandedGroups.isEmpty()

            ModalBottomSheet(
                onDismissRequest = { showGroupsSheet = false },
                sheetState = groupsSheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                ) {
                    // Groups content
                    GroupsCard(
                        serviceStatus = currentServiceStatus,
                        commandClient = dashboardViewModel.commandClient,
                        viewModel = groupsViewModel,
                        listHeaderContent = {
                            Row(
                                modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.title_groups),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (groupsUiState.groups.isNotEmpty()) {
                                    IconButton(onClick = { groupsViewModel.toggleAllGroups() }) {
                                        Icon(
                                            imageVector = if (allCollapsed) {
                                                Icons.Default.UnfoldMore
                                            } else {
                                                Icons.Default.UnfoldLess
                                            },
                                            contentDescription = if (allCollapsed) {
                                                stringResource(R.string.expand_all)
                                            } else {
                                                stringResource(R.string.collapse_all)
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        asSheet = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Connections ModalBottomSheet
        if (showConnectionsSheet && !useNavigationRail) {
            val connectionsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val connectionsViewModel: ConnectionsViewModel = viewModel()
            val connectionsUiState by connectionsViewModel.uiState.collectAsState()
            var selectedConnectionId by remember { mutableStateOf<String?>(null) }
            val selectedConnection = connectionsUiState.allConnections.find { it.id == selectedConnectionId }
            var cachedConnection by remember { mutableStateOf<Connection?>(null) }
            if (selectedConnection != null) {
                cachedConnection = selectedConnection
            } else if (selectedConnectionId != null && cachedConnection?.isActive == true) {
                cachedConnection = cachedConnection?.copy(closedAt = System.currentTimeMillis())
            }
            val displayConnection = if (selectedConnectionId != null) cachedConnection else null

            LaunchedEffect(Unit) {
                connectionsViewModel.setVisible(true)
            }

            DisposableEffect(Unit) {
                onDispose {
                    connectionsViewModel.setVisible(false)
                }
            }

            ModalBottomSheet(
                onDismissRequest = {
                    showConnectionsSheet = false
                    selectedConnectionId = null
                },
                sheetState = connectionsSheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                ) {
                    if (displayConnection != null) {
                        ConnectionDetailsScreen(
                            connection = displayConnection,
                            onBack = { selectedConnectionId = null },
                            onClose = {
                                selectedConnectionId?.let { connectionsViewModel.closeConnection(it) }
                            },
                            asSheet = true,
                        )
                    } else {
                        ConnectionsPage(
                            serviceStatus = currentServiceStatus,
                            viewModel = connectionsViewModel,
                            asSheet = true,
                            showTitle = true,
                            onConnectionClick = { selectedConnectionId = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    override fun onServiceStatusChanged(status: Status) {
        currentServiceStatus = status
        // Update service status in ViewModels
        if (::dashboardViewModel.isInitialized) {
            dashboardViewModel.updateServiceStatus(status)
            if (status == Status.Stopped && usesWestlineManagedFlow()) {
                lifecycleScope.launch(Dispatchers.IO) {
                    dashboardViewModel.refreshProvisioningState()
                }
            }
        }
    }

    fun reconnect() {
        connection.reconnect()
    }

    private fun applyServiceChanges() {
        if (currentServiceStatus != Status.Started) {
            return
        }
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Settings.rebuildServiceMode()
                io.nekohasekai.sfa.bg.BoxService.stop()
                repeat(30) {
                    if (currentServiceStatus == Status.Stopped) {
                        return@repeat
                    }
                    delay(100L)
                }
                withContext(Dispatchers.Main) {
                    startService()
                }
            } catch (e: Exception) {
                onServiceAlert(Alert.StartService, e.message)
            }
        }
    }

    override fun onServiceAlert(type: Alert, message: String?) {
        when (type) {
            Alert.RequestLocationPermission -> {
                return requestLocationPermission()
            }

            else -> {
                currentAlert = Pair(type, message)
            }
        }
    }

    private fun requestLocationPermission() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestFineLocationPermission()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            requestBackgroundLocationPermission()
        }
    }

    private fun requestFineLocationPermission() {
        // Show location permission dialog in Compose UI
        showLocationPermissionDialog = true
    }

    private fun requestBackgroundLocationPermission() {
        // Show background location permission dialog in Compose UI
        showBackgroundLocationDialog = true
    }

    private fun buildPaymentSuccessMessage(
        snapshot: io.nekohasekai.sfa.provisioning.ProvisioningSnapshot,
    ): String {
        val paidUntil = snapshot.paidUntil
        return if (paidUntil != null && snapshot.state == ProvisioningState.PaidActive) {
            val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM)
            getString(
                R.string.simple_payment_success_paid_until,
                formatter.format(Date(paidUntil)),
            )
        } else {
            getString(R.string.simple_payment_success_active)
        }
    }

    private fun handleSuccessfulPaymentReturn(
        snapshot: io.nekohasekai.sfa.provisioning.ProvisioningSnapshot,
        navController: androidx.navigation.NavHostController,
        onPaymentSuccess: (String) -> Unit,
    ) {
        navigateToDashboardAfterPayment(navController)
        onPaymentSuccess(buildPaymentSuccessMessage(snapshot))
    }

    private fun navigateToDashboardAfterPayment(
        navController: androidx.navigation.NavHostController,
    ) {
        navController.navigate(Screen.Dashboard.route) {
            popUpTo(Screen.Dashboard.route) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    @Composable
    private fun PaymentSuccessDialog(
        message: String,
        onDismiss: () -> Unit,
    ) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
        ) {
            val dialogShape = RoundedCornerShape(32.dp)
            Surface(color = Color.Transparent) {
                SimpleGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .clip(dialogShape)
                        .background(SimplePremiumDefaults.GlassSurfaceRaised.copy(alpha = 0.98f)),
                    shape = dialogShape,
                    contentPadding = PaddingValues(24.dp),
                    active = true,
                ) {
                    SimpleSectionEyebrow(text = stringResource(R.string.simple_payment_success_eyebrow))
                    Text(
                        text = stringResource(R.string.success),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SimplePremiumDefaults.TextMuted,
                    )
                    SimplePremiumPrimaryButton(
                        text = stringResource(R.string.ok),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onDismiss,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        connection.disconnect()
        super.onDestroy()
    }

    @Composable
    private fun ServiceAlertDialog(alertType: Alert, message: String?, onDismiss: () -> Unit) {
        val title =
            when (alertType) {
                Alert.RequestNotificationPermission -> stringResource(R.string.notification_permission_title)
                Alert.NoInternetConnection -> stringResource(R.string.error_title)
                Alert.StartCommandServer -> stringResource(R.string.error_start_command_server)
                Alert.CreateService -> stringResource(R.string.error_create_service)
                Alert.StartService -> stringResource(R.string.error_start_service)
                else -> null
            }

        val dialogMessage =
            when (alertType) {
                Alert.RequestVPNPermission -> stringResource(R.string.error_missing_vpn_permission)
                Alert.RequestNotificationPermission -> stringResource(R.string.notification_permission_required_description)
                Alert.EmptyConfiguration -> stringResource(R.string.error_empty_configuration)
                Alert.NoInternetConnection -> stringResource(R.string.error_no_internet_connection)
                else -> message
            }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = title?.let { { Text(text = it) } },
            text = dialogMessage?.let { { Text(text = it) } },
            shape = RoundedCornerShape(28.dp),
            containerColor = SimplePremiumDefaults.GlassSurfaceRaised,
            titleContentColor = SimplePremiumDefaults.TextPrimary,
            textContentColor = SimplePremiumDefaults.TextMuted,
            tonalElevation = 0.dp,
            confirmButton = {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = SimplePremiumDefaults.Emerald,
                    ),
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }

    @Composable
    private fun LocationPermissionDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.location_permission_title)) },
            text = { Text(stringResource(R.string.location_permission_description)) },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.no_thanks))
                }
            },
        )
    }

    @Composable
    private fun BackgroundLocationPermissionDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.location_permission_title)) },
            text = { Text(stringResource(R.string.location_permission_background_description)) },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.no_thanks))
                }
            },
        )
    }
}
