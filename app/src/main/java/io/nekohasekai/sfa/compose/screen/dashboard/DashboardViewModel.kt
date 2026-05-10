package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.lifecycle.viewModelScope
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.OutboundGroup
import io.nekohasekai.libbox.StatusMessage
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.bg.BoxService
import io.nekohasekai.sfa.compose.base.BaseViewModel
import io.nekohasekai.sfa.compose.base.UiEvent
import io.nekohasekai.sfa.compose.model.Group as ProxyGroupModel
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import io.nekohasekai.sfa.provisioning.ProvisioningRemoteFetcher
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import io.nekohasekai.sfa.provisioning.requiresEntitlementStop
import io.nekohasekai.sfa.utils.AppLifecycleObserver
import io.nekohasekai.sfa.utils.CommandClient
import io.nekohasekai.sfa.utils.StandaloneCommandClientRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.Date

private const val DASHBOARD_URL_TEST_MIN_INTERVAL_MS = 10_000L
private const val DASHBOARD_PING_REFRESH_INTERVAL_MS = 5_000L
private val DASHBOARD_PUBLIC_PING_URLS = listOf(
    "https://www.gstatic.com/generate_204",
    "https://cp.cloudflare.com/generate_204",
)

enum class CardGroup {
    ClashMode,
    UploadTraffic,
    DownloadTraffic,
    Debug,
    Connections,
    SystemProxy,
    Profiles,
}

enum class CardWidth {
    Half,
    Full,
}

enum class SimpleAppsRouteMode {
    AllApps,
    OnlySelected,
    BypassSelected,
}

data class SimpleAppsRouteState(
    val selectedAppsCount: Int = 0,
    val routeMode: SimpleAppsRouteMode = SimpleAppsRouteMode.AllApps,
)

data class DashboardUiState(
    val serviceStatus: Status = Status.Stopped,
    val profiles: List<Profile> = emptyList(),
    val selectedProfileId: Long = -1L,
    val selectedProfileName: String? = null,
    val selectedProxyLocation: String? = null,
    val selectedProxyDelayMs: Int? = null,
    val dashboardPingMs: Int? = null,
    val isLoading: Boolean = false,
    val hasGroups: Boolean = false,
    val groupsCount: Int = 0,
    val availableLocationCount: Int = 0,
    val connectionsCount: Int = 0,
    val serviceStartTime: Long? = null,
    val deprecatedNotes: List<DeprecatedNote> = emptyList(),
    val showDeprecatedDialog: Boolean = false,
    val showAddProfileSheet: Boolean = false,
    val showProfilePickerSheet: Boolean = false,
    val updatingProfileId: Long? = null,
    val updatedProfileId: Long? = null,
    val provisioningState: ProvisioningState = ProvisioningState.Anonymous,
    val initialProvisioningLoaded: Boolean = false,
    val initialProfilesLoaded: Boolean = false,
    val provisioningStatus: RemoteSubscriptionStatus? = null,
    val provisioningProfileName: String? = null,
    val provisioningTrialEndsAt: Long? = null,
    val provisioningPaidUntil: Long? = null,
    val provisioningPriceRub: Int = 200,
    val hasRecoveryCode: Boolean = false,
    val provisioningErrorMessage: String? = null,
    val showReferralPromoDialog: Boolean = false,
    val referralPromoCodeInput: String = "",
    val referralPromoErrorMessage: String? = null,
    val referralPromoInProgress: Boolean = false,
    val showRestoreDiscountPromoDialog: Boolean = false,
    val restoreDiscountPromoCodeInput: String = "",
    val simpleAppsRouteState: SimpleAppsRouteState = SimpleAppsRouteState(),
    // Status
    val memory: String = "",
    val goroutines: String = "",
    val isStatusVisible: Boolean = false,
    // Traffic
    val trafficVisible: Boolean = false,
    val connectionsIn: String = "0",
    val connectionsOut: String = "0",
    val uplink: String = "0 B/s",
    val downlink: String = "0 B/s",
    val uplinkTotal: String = "0 B",
    val downlinkTotal: String = "0 B",
    val uplinkHistory: List<Float> = List(30) { 0f },
    val downlinkHistory: List<Float> = List(30) { 0f },
    // Clash Mode
    val clashModeVisible: Boolean = false,
    val clashModes: List<String> = emptyList(),
    val selectedClashMode: String = "",
    // System Proxy
    val systemProxyVisible: Boolean = false,
    val systemProxyEnabled: Boolean = false,
    val systemProxySwitching: Boolean = false,
    // Card visibility settings
    val visibleCards: Set<CardGroup> =
        setOf(
            CardGroup.ClashMode,
            CardGroup.UploadTraffic,
            CardGroup.DownloadTraffic,
            CardGroup.Debug,
            CardGroup.Connections,
            CardGroup.SystemProxy,
            CardGroup.Profiles,
        ),
    val cardOrder: List<CardGroup> =
        listOf(
            CardGroup.UploadTraffic,
            CardGroup.DownloadTraffic,
            CardGroup.Debug,
            CardGroup.Connections,
            CardGroup.SystemProxy,
            CardGroup.ClashMode,
            CardGroup.Profiles,
        ),
    val cardWidths: Map<CardGroup, CardWidth> =
        mapOf(
            CardGroup.ClashMode to CardWidth.Full,
            CardGroup.UploadTraffic to CardWidth.Half,
            CardGroup.DownloadTraffic to CardWidth.Half,
            CardGroup.Debug to CardWidth.Half,
            CardGroup.Connections to CardWidth.Half,
            CardGroup.SystemProxy to CardWidth.Full,
            CardGroup.Profiles to CardWidth.Full,
        ),
    val showCardSettingsDialog: Boolean = false,
) {
    data class DeprecatedNote(val message: String, val migrationLink: String?)

    val initialAccessCheckComplete: Boolean
        get() = initialProvisioningLoaded && initialProfilesLoaded
}

// DashboardViewModel now only uses UiEvent for all events
// No need for DashboardEvent anymore as all events are handled globally

class DashboardViewModel :
    BaseViewModel<DashboardUiState, UiEvent>(),
    CommandClient.Handler {
    private val _serviceStatus = MutableStateFlow(Status.Stopped)
    val serviceStatus: StateFlow<Status> = _serviceStatus.asStateFlow()
    private var openCheckoutAfterStopRequested: Boolean = false
    private var dashboardPingRefreshJob: Job? = null
    private var dashboardUrlTestPending: Boolean = false
    private var lastDashboardUrlTestAt: Long = 0L
    private var dashboardUrlTestTargets: List<String> = emptyList()
    private var restoreDiscountPromoSnapshot: ProvisioningSnapshot? = null

    internal val commandClient =
        CommandClient(
            viewModelScope,
            listOf(
                CommandClient.ConnectionType.Status,
                CommandClient.ConnectionType.ClashMode,
                CommandClient.ConnectionType.Groups,
            ),
            this,
        )

    override fun createInitialState(): DashboardUiState {
        val savedOrder = loadItemOrder()
        val disabledItems = loadDisabledItems()
        val simpleAppsRouteState = loadSimpleAppsRouteState()

        // Calculate visible items (all items minus disabled)
        val allItems = CardGroup.values().toSet()
        val visibleCards = allItems - disabledItems

        return DashboardUiState(
            cardOrder = savedOrder,
            visibleCards = visibleCards,
            simpleAppsRouteState = simpleAppsRouteState,
        )
    }

    init {
        observeProvisioningState()
        loadProfiles()
        refreshProvisioningState()
        ProfileManager.registerCallback(::onProfilesChanged)

        viewModelScope.launch {
            AppLifecycleObserver.isForeground.collect { foreground ->
                if (foreground) {
                    refreshProvisioningState()
                    if (_serviceStatus.value == Status.Started) {
                        commandClient.connect()
                        startDashboardPingUpdates()
                    }
                } else {
                    stopDashboardPingUpdates()
                    if (_serviceStatus.value == Status.Started) {
                        commandClient.disconnect()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopDashboardPingUpdates()
        ProfileManager.unregisterCallback(::onProfilesChanged)
        commandClient.disconnect()
    }

    private fun observeProvisioningState() {
        viewModelScope.launch(Dispatchers.IO) {
            val cachedSnapshot = ProvisioningRepository.ensureCachedSnapshotLoaded()
            withContext(Dispatchers.Main) {
                updateProvisioningState(cachedSnapshot)
            }
            ProvisioningRepository.sessionSnapshot.collect { snapshot ->
                withContext(Dispatchers.Main) {
                    updateProvisioningState(snapshot)
                }
            }
        }
    }

    private fun onProfilesChanged() {
        loadProfiles()
    }

    fun refreshSimpleDashboardSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val appsRouteState = loadSimpleAppsRouteState()
            withContext(Dispatchers.Main) {
                updateState {
                    copy(simpleAppsRouteState = appsRouteState)
                }
            }
        }
    }

    fun refreshProvisioningState(force: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ProvisioningRepository.clearManagedProfileIfMissing()
                ProvisioningRepository.refreshSharedSubscriptionState(force = force)
            }.onFailure {
                val snapshot = ProvisioningRepository.ensureCachedSnapshotLoaded()
                withContext(Dispatchers.Main) {
                    val shouldShowRefreshError =
                        snapshot.state == ProvisioningState.Anonymous || snapshot.state == ProvisioningState.Error
                    updateProvisioningState(
                        snapshot = snapshot,
                        errorMessage = if (shouldShowRefreshError) {
                            ProvisioningRepository.userFacingErrorMessage(
                                it,
                                ProvisioningRepository.ErrorContext.Refresh,
                            )
                        } else {
                            currentState.provisioningErrorMessage
                        },
                    )
                }
            }
        }
    }

    private fun loadProfiles() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val profiles = ProfileManager.list()
                val selectedId = Settings.selectedProfile

                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            profiles = profiles,
                            selectedProfileId = selectedId,
                            selectedProfileName = profiles.find { it.id == selectedId }?.name,
                            initialProfilesLoaded = true,
                        )
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    updateState { copy(initialProfilesLoaded = true) }
                }
                sendError(e)
            }
        }
    }

    private fun checkDeprecatedNotes() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Check if deprecated warnings are disabled
                if (Settings.disableDeprecatedWarnings) {
                    return@launch
                }

                val notes = StandaloneCommandClientRunner.runQuery("load deprecated notes") { client ->
                    client.deprecatedNotes
                }
                if (notes.hasNext()) {
                    val notesList = mutableListOf<DashboardUiState.DeprecatedNote>()
                    while (notes.hasNext()) {
                        val note = notes.next()
                        notesList.add(
                            DashboardUiState.DeprecatedNote(
                                message = note.message(),
                                migrationLink = note.migrationLink,
                            ),
                        )
                    }
                    withContext(Dispatchers.Main) {
                        updateState {
                            copy(
                                deprecatedNotes = notesList,
                                showDeprecatedDialog = notesList.isNotEmpty(),
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                sendError(e)
            }
        }
    }

    fun toggleService() {
        when (currentState.serviceStatus) {
            Status.Starting, Status.Started -> stopService()
            Status.Stopped -> sendGlobalEvent(UiEvent.RequestStartService)
            else -> { /* Ignore while transitioning */ }
        }
    }

    fun handlePrimaryAction() {
        when (currentState.provisioningState) {
            ProvisioningState.Anonymous, ProvisioningState.Error ->
                if (BuildConfig.ALLOW_TRIAL) {
                    requestReferralPromoBeforeTrial()
                }
            ProvisioningState.Expired -> {
                if (_serviceStatus.value == Status.Stopping) {
                    return
                }
                if (_serviceStatus.value == Status.Started || _serviceStatus.value == Status.Starting) {
                    openCheckoutAfterStopRequested = true
                    stopService()
                } else {
                    openCheckout()
                }
            }
            ProvisioningState.Provisioning, ProvisioningState.Restoring -> return
            ProvisioningState.TrialActive, ProvisioningState.PaidActive -> {
                if (currentState.selectedProfileId == -1L) {
                    if (BuildConfig.ALLOW_TRIAL) {
                        bootstrapManagedAccess()
                    }
                } else {
                    toggleService()
                }
            }
        }
    }

    fun onAccessRestored(snapshot: ProvisioningSnapshot) {
        updateProvisioningState(snapshot)
        if (ProvisioningRepository.shouldShowDiscountPromoPrompt(snapshot)) {
            restoreDiscountPromoSnapshot = snapshot
            updateState {
                copy(
                    showRestoreDiscountPromoDialog = true,
                    restoreDiscountPromoCodeInput = "",
                )
            }
        } else {
            restoreDiscountPromoSnapshot = null
            loadProfiles()
        }
    }

    fun updateRestoreDiscountPromoCode(code: String) {
        updateState { copy(restoreDiscountPromoCodeInput = code) }
    }

    fun applyRestoreDiscountPromoAndContinue() {
        restoreDiscountPromoSnapshot ?: return
        ProvisioningRepository.rememberPendingDiscountPromoCode(currentState.restoreDiscountPromoCodeInput)
        finishRestoreDiscountPromoPrompt()
    }

    fun skipRestoreDiscountPromoAndContinue() {
        restoreDiscountPromoSnapshot?.accountId?.let(ProvisioningRepository::markDiscountPromoPromptSkipped)
        finishRestoreDiscountPromoPrompt()
    }

    private fun finishRestoreDiscountPromoPrompt() {
        restoreDiscountPromoSnapshot = null
        updateState {
            copy(
                showRestoreDiscountPromoDialog = false,
                restoreDiscountPromoCodeInput = "",
            )
        }
        loadProfiles()
    }

    fun updateReferralPromoCode(code: String) {
        updateState { copy(referralPromoCodeInput = code, referralPromoErrorMessage = null) }
    }

    fun dismissReferralPromoDialog() {
        if (currentState.referralPromoInProgress) {
            return
        }
        updateState {
            copy(
                showReferralPromoDialog = false,
                referralPromoErrorMessage = null,
            )
        }
    }

    fun skipReferralPromoAndStartTrial() {
        if (currentState.referralPromoInProgress) {
            return
        }
        updateState {
            copy(
                showReferralPromoDialog = false,
                referralPromoCodeInput = "",
                referralPromoErrorMessage = null,
            )
        }
        bootstrapManagedAccess()
    }

    fun applyReferralPromoAndStartTrial() {
        val promoCode = currentState.referralPromoCodeInput
        if (promoCode.isBlank() || currentState.referralPromoInProgress) {
            return
        }
        bootstrapManagedAccess(referralPromoCode = promoCode)
    }

    private fun requestReferralPromoBeforeTrial() {
        updateState {
            copy(
                showReferralPromoDialog = true,
                referralPromoErrorMessage = null,
            )
        }
    }

    private fun bootstrapManagedAccess(referralPromoCode: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val hasReferralPromoCode = !referralPromoCode.isNullOrBlank()
            try {
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isLoading = true,
                            referralPromoInProgress = hasReferralPromoCode,
                            provisioningState = ProvisioningState.Provisioning,
                            provisioningErrorMessage = null,
                        )
                    }
                }
                val snapshot = ProvisioningRepository.bootstrap(referralPromoCode)
                updateProvisioningState(snapshot)
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            showReferralPromoDialog = false,
                            referralPromoCodeInput = "",
                            referralPromoErrorMessage = null,
                        )
                    }
                }
                loadProfiles()
                sendGlobalEvent(UiEvent.RequestStartService)
            } catch (e: Exception) {
                val message = ProvisioningRepository.userFacingErrorMessage(
                    e,
                    ProvisioningRepository.ErrorContext.Bootstrap,
                )
                withContext(Dispatchers.Main) {
                    updateState {
                        if (hasReferralPromoCode) {
                            copy(
                                provisioningState = ProvisioningState.Anonymous,
                                provisioningErrorMessage = null,
                                showReferralPromoDialog = true,
                                referralPromoErrorMessage = message,
                            )
                        } else {
                            copy(
                                provisioningState = ProvisioningState.Error,
                                provisioningErrorMessage = message,
                            )
                        }
                    }
                }
                if (!hasReferralPromoCode) {
                    sendError(e)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    updateState { copy(isLoading = false, referralPromoInProgress = false) }
                }
            }
        }
    }

    private fun updateProvisioningState(
        snapshot: ProvisioningSnapshot,
        errorMessage: String? = snapshot.lastError?.let {
            ProvisioningRepository.userFacingErrorMessage(
                it,
                ProvisioningRepository.ErrorContext.Refresh,
            )
        },
    ) {
        updateState {
            copy(
                provisioningState = snapshot.state,
                provisioningStatus = snapshot.subscriptionStatus,
                provisioningProfileName = snapshot.profileName,
                provisioningTrialEndsAt = snapshot.trialEndsAt,
                provisioningPaidUntil = snapshot.paidUntil,
                provisioningPriceRub = snapshot.priceRub,
                hasRecoveryCode = snapshot.hasRecoveryCode,
                initialProvisioningLoaded = true,
                provisioningErrorMessage = errorMessage,
            )
        }
        if (snapshot.state != ProvisioningState.Expired) {
            openCheckoutAfterStopRequested = false
        }
        if (shouldStopActiveManagedService(snapshot) && isServiceActiveOrTransitioning()) {
            stopService()
        }
    }

    private fun shouldStopActiveManagedService(snapshot: ProvisioningSnapshot): Boolean =
        requiresEntitlementStop(snapshot) && isSelectedProfileManaged()

    private fun isSelectedProfileManaged(): Boolean {
        val selectedProfileId = currentState.selectedProfileId
        if (selectedProfileId == -1L) {
            return false
        }
        if (selectedProfileId == Settings.provisioningManagedProfileId) {
            return true
        }
        val selectedProfile = currentState.profiles.find { it.id == selectedProfileId } ?: return false
        return ProvisioningRepository.isManagedRemoteUrl(selectedProfile.typed.remoteURL)
    }

    private fun openCheckout() {
        sendGlobalEvent(UiEvent.OpenBillingPlans)
    }

    private fun stopService() {
        sendGlobalEvent(UiEvent.RequestStopService)
    }

    private fun isServiceActiveOrTransitioning(): Boolean =
        _serviceStatus.value == Status.Started ||
            _serviceStatus.value == Status.Starting ||
            _serviceStatus.value == Status.Stopping

    fun dismissDeprecatedNote() {
        val notes = currentState.deprecatedNotes
        if (notes.isNotEmpty()) {
            updateState {
                copy(
                    deprecatedNotes = notes.drop(1),
                    showDeprecatedDialog = notes.size > 1,
                )
            }
        }
    }

    fun selectProfile(profileId: Long) {
        if (currentState.isLoading) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                updateState { copy(isLoading = true) }
                val profile = ProfileManager.get(profileId) ?: return@launch

                Settings.selectedProfile = profileId

                // Check if service is running
                if (_serviceStatus.value == Status.Started) {
                    val restart = Settings.rebuildServiceMode()
                    if (restart) {
                        // Need full restart
                        BoxService.stop()
                        sendGlobalEvent(UiEvent.RequestReconnectService)
                        for (i in 0 until 30) {
                            if (_serviceStatus.value == Status.Stopped) {
                                break
                            }
                            delay(100L)
                        }
                        sendGlobalEvent(UiEvent.RequestStartService)
                    } else {
                        // Just reload
                        StandaloneCommandClientRunner.runCommand("reload service after profile change") { client ->
                            client.serviceReload()
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    loadProfiles()
                }
            } catch (e: Exception) {
                sendError(e)
            } finally {
                updateState { copy(isLoading = false) }
            }
        }
    }

    fun editProfile(profile: Profile) {
        sendGlobalEvent(UiEvent.EditProfile(profile.id))
    }

    fun deleteProfile(profile: Profile) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val deletingSelected = profile.id == Settings.selectedProfile
                val remainingProfiles = currentState.profiles.filter { p -> p.id != profile.id }
                val fallbackProfile = if (deletingSelected) remainingProfiles.firstOrNull() else null

                // Update UI immediately for responsiveness
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            profiles = remainingProfiles,
                            selectedProfileId = if (deletingSelected) fallbackProfile?.id ?: -1L else selectedProfileId,
                            selectedProfileName = if (deletingSelected) fallbackProfile?.name else selectedProfileName,
                        )
                    }
                }

                if (deletingSelected) {
                    if (_serviceStatus.value == Status.Started || _serviceStatus.value == Status.Starting) {
                        BoxService.stop()
                    }
                    Settings.selectedProfile = fallbackProfile?.id ?: -1L
                }

                runCatching {
                    profile.typed.path
                        .takeIf { it.isNotBlank() }
                        ?.let { File(it) }
                        ?.takeIf { it.exists() }
                        ?.delete()
                }

                // Then delete from database
                ProfileManager.delete(profile)
            } catch (e: Exception) {
                // Reload profiles if deletion fails
                loadProfiles()
                sendError(e)
            }
        }
    }

    fun shareProfile(profile: Profile) {
        // Handled directly in ProfilesCard
    }

    fun shareProfileURL(profile: Profile) {
        // Handled directly in ProfilesCard
    }

    fun updateProfile(profile: Profile) {
        if (profile.typed.type != TypedProfile.Type.Remote) return

        viewModelScope.launch(Dispatchers.IO) {
            // Set updating state
            withContext(Dispatchers.Main) {
                updateState { copy(updatingProfileId = profile.id) }
            }

            try {
                // Fetch remote config
                val content = ProvisioningRemoteFetcher.fetch(profile.typed.remoteURL)
                Libbox.checkConfig(content)

                // Check if content changed
                val file = File(profile.typed.path)
                var contentChanged = false
                if (!file.exists() || file.readText() != content) {
                    file.writeText(content)
                    contentChanged = true
                }

                // Update last updated time
                profile.typed.lastUpdated = Date()
                ProfileManager.update(profile)

                // Reload profiles
                loadProfiles()

                // Show success state
                withContext(Dispatchers.Main) {
                    updateState { copy(updatingProfileId = null, updatedProfileId = profile.id) }
                }

                // Clear success state after delay
                withContext(Dispatchers.Main) {
                    delay(1500)
                    updateState { copy(updatedProfileId = null) }
                }

                // Restart service if this is the selected profile and content changed
                if (contentChanged && profile.id == Settings.selectedProfile) {
                    withContext(Dispatchers.Main) {
                        sendGlobalEvent(UiEvent.RequestReconnectService)
                    }
                }
            } catch (e: Exception) {
                sendError(e)
                // Clear updating state on error
                withContext(Dispatchers.Main) {
                    updateState { copy(updatingProfileId = null) }
                }
            }
        }
    }

    fun moveProfile(from: Int, to: Int) {
        val currentProfiles = currentState.profiles.toMutableList()

        if (from < to) {
            for (i in from until to) {
                Collections.swap(currentProfiles, i, i + 1)
            }
        } else {
            for (i in from downTo to + 1) {
                Collections.swap(currentProfiles, i, i - 1)
            }
        }

        // Update UI immediately
        updateState { copy(profiles = currentProfiles) }

        // Update user order in database
        viewModelScope.launch(Dispatchers.IO) {
            currentProfiles.forEachIndexed { index, profile ->
                profile.userOrder = index.toLong()
            }
            ProfileManager.update(currentProfiles)
        }
    }

    fun showAddProfileSheet() {
        updateState { copy(showAddProfileSheet = true) }
    }

    fun hideAddProfileSheet() {
        updateState { copy(showAddProfileSheet = false) }
    }

    fun showProfilePickerSheet() {
        updateState { copy(showProfilePickerSheet = true) }
    }

    fun hideProfilePickerSheet() {
        updateState { copy(showProfilePickerSheet = false) }
    }

    fun updateServiceStatus(status: Status) {
        viewModelScope.launch {
            _serviceStatus.emit(status)
            updateState {
                copy(
                    serviceStatus = status,
                    isStatusVisible = status == Status.Starting || status == Status.Started,
                )
            }
            handleServiceStatusChange(status)
        }
    }

    private fun handleServiceStatusChange(status: Status) {
        val snapshot = ProvisioningSnapshot(state = currentState.provisioningState)
        if ((status == Status.Started || status == Status.Starting) && shouldStopActiveManagedService(snapshot)) {
            stopService()
        }
        when (status) {
            Status.Started -> {
                checkDeprecatedNotes()
                dashboardUrlTestPending = true
                dashboardUrlTestTargets = emptyList()
                updateState { copy(dashboardPingMs = null) }
                if (AppLifecycleObserver.isForeground.value) {
                    commandClient.connect()
                    startDashboardPingUpdates()
                }
                reloadSystemProxyStatus()
                reloadStartedAt()
            }

            Status.Stopped -> {
                stopDashboardPingUpdates()
                dashboardUrlTestPending = false
                lastDashboardUrlTestAt = 0L
                dashboardUrlTestTargets = emptyList()
                commandClient.disconnect()
                updateState {
                    copy(
                        hasGroups = false,
                        groupsCount = 0,
                        availableLocationCount = 0,
                        dashboardPingMs = null,
                        connectionsCount = 0,
                        serviceStartTime = null,
                        clashModeVisible = false,
                        systemProxyVisible = false,
                        trafficVisible = false,
                        memory = "",
                        goroutines = "",
                        connectionsIn = "0",
                        connectionsOut = "0",
                        uplink = "0 B/s",
                        downlink = "0 B/s",
                        uplinkTotal = "0 B",
                        downlinkTotal = "0 B",
                        uplinkHistory = List(30) { 0f },
                        downlinkHistory = List(30) { 0f },
                    )
                }
                if (openCheckoutAfterStopRequested && currentState.provisioningState == ProvisioningState.Expired) {
                    openCheckoutAfterStopRequested = false
                    openCheckout()
                } else {
                    openCheckoutAfterStopRequested = false
                }
            }

            else -> {}
        }
    }

    private fun reloadStartedAt() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val startedAt = StandaloneCommandClientRunner.runQuery("read service start time") { client ->
                    client.startedAt
                }
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(serviceStartTime = startedAt)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun reloadSystemProxyStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val status = StandaloneCommandClientRunner.runQuery("read system proxy status") { client ->
                    client.systemProxyStatus
                }
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            systemProxyVisible = status.available,
                            systemProxyEnabled = status.enabled,
                        )
                    }
                }
            } catch (e: Exception) {
                // Ignore errors
            }
        }
    }

    fun toggleSystemProxy(enabled: Boolean) {
        if (currentState.systemProxySwitching) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                updateState { copy(systemProxySwitching = true) }
                Settings.systemProxyEnabled = enabled
                StandaloneCommandClientRunner.runCommand("toggle system proxy") { client ->
                    client.setSystemProxyEnabled(enabled)
                }
                delay(1000L)
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            systemProxyEnabled = enabled,
                            systemProxySwitching = false,
                        )
                    }
                }
            } catch (e: Exception) {
                sendError(e)
                updateState { copy(systemProxySwitching = false) }
            }
        }
    }

    fun selectClashMode(mode: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                StandaloneCommandClientRunner.runCommand("change routing mode") { client ->
                    client.setClashMode(mode)
                }
                // Update UI state directly without reconnecting
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(selectedClashMode = mode)
                    }
                }
            } catch (e: Exception) {
                sendError(e)
            }
        }
    }

    // CommandClient.Handler implementation
    override fun onConnected() {
        viewModelScope.launch(Dispatchers.Main) {
            updateState { copy(isStatusVisible = true) }
        }
    }

    override fun onDisconnected() {
        viewModelScope.launch(Dispatchers.Main) {
            updateState {
                copy(
                    memory = "",
                    goroutines = "",
                    isStatusVisible = false,
                )
            }
        }
    }

    override fun updateStatus(status: StatusMessage) {
        viewModelScope.launch(Dispatchers.Main) {
            updateState {
                // Update history by adding new values and removing old ones
                val newUplinkHistory = (uplinkHistory.drop(1) + status.uplink.toFloat())
                val newDownlinkHistory = (downlinkHistory.drop(1) + status.downlink.toFloat())

                // Format the total values
                val newUplinkTotal = Libbox.formatBytes(status.uplinkTotal)
                val newDownlinkTotal = Libbox.formatBytes(status.downlinkTotal)

                copy(
                    memory = Libbox.formatBytes(status.memory),
                    goroutines = status.goroutines.toString(),
                    // Only set trafficVisible to true, never back to false from status updates
                    trafficVisible = if (status.trafficAvailable) true else trafficVisible,
                    connectionsCount = status.connectionsIn,
                    connectionsIn = status.connectionsIn.toString(),
                    connectionsOut = status.connectionsOut.toString(),
                    uplink = "${Libbox.formatBytes(status.uplink)}/s",
                    downlink = "${Libbox.formatBytes(status.downlink)}/s",
                    // Only update total values if they've actually changed
                    uplinkTotal = if (newUplinkTotal != uplinkTotal) newUplinkTotal else uplinkTotal,
                    downlinkTotal = if (newDownlinkTotal != downlinkTotal) newDownlinkTotal else downlinkTotal,
                    uplinkHistory = newUplinkHistory,
                    downlinkHistory = newDownlinkHistory,
                )
            }
        }
    }

    override fun initializeClashMode(modeList: List<String>, currentMode: String) {
        viewModelScope.launch(Dispatchers.Main) {
            updateState {
                copy(
                    clashModeVisible = modeList.size > 1,
                    clashModes = modeList,
                    selectedClashMode = currentMode,
                )
            }
        }
    }

    override fun updateClashMode(newMode: String) {
        viewModelScope.launch(Dispatchers.Main) {
            updateState {
                copy(selectedClashMode = newMode)
            }
        }
    }

    override fun updateGroups(newGroups: MutableList<OutboundGroup>) {
        viewModelScope.launch(Dispatchers.Main) {
            var selectedLocation: String? = null
            var selectedDelay: Int? = null
            val selectableGroupTags = mutableListOf<String>()
            for (groupData in newGroups) {
                val group = ProxyGroupModel(groupData)
                if (group.selectable) {
                    selectableGroupTags += group.tag
                }
                val selectedItem = group.items.firstOrNull { item -> item.tag == group.selected }
                if (selectedItem != null) {
                    selectedLocation = selectedItem.tag
                    selectedDelay = selectedItem.urlTestDelay.takeIf { it > 0 }
                    if (selectedDelay != null) {
                        break
                    }
                }
                if (selectedDelay == null) {
                    selectedDelay = group.items.firstNotNullOfOrNull { item ->
                        item.urlTestDelay.takeIf { it > 0 }
                    }
                }
            }
            dashboardUrlTestTargets = selectableGroupTags
            maybeRequestDashboardUrlTest(selectedDelay)
            val hasGroups = newGroups.isNotEmpty()
            val availableLocationCount = newGroups
                .map { groupData -> ProxyGroupModel(groupData) }
                .filter { group -> group.selectable }
                .sumOf { group -> group.items.size }
            updateState {
                copy(
                    hasGroups = hasGroups,
                    groupsCount = newGroups.size,
                    availableLocationCount = availableLocationCount,
                    selectedProxyLocation = selectedLocation,
                    selectedProxyDelayMs = selectedDelay,
                )
            }
        }
    }

    private fun maybeRequestDashboardUrlTest(
        selectedDelay: Int?,
    ) {
        if (_serviceStatus.value != Status.Started) {
            return
        }
        if (selectedDelay != null) {
            dashboardUrlTestPending = false
            return
        }
        val targetGroups = dashboardUrlTestTargets.filter { it.isNotBlank() }
        if (!dashboardUrlTestPending || targetGroups.isEmpty()) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastDashboardUrlTestAt < DASHBOARD_URL_TEST_MIN_INTERVAL_MS) {
            return
        }
        lastDashboardUrlTestAt = now
        viewModelScope.launch(Dispatchers.IO) {
            targetGroups.forEach { groupTag ->
                runCatching {
                    StandaloneCommandClientRunner.runCommand("run dashboard url test") { client ->
                        client.urlTest(groupTag)
                    }
                }
            }
        }
    }

    private fun startDashboardPingUpdates() {
        if (dashboardPingRefreshJob?.isActive == true) {
            return
        }
        dashboardPingRefreshJob = viewModelScope.launch {
            while (_serviceStatus.value == Status.Started && AppLifecycleObserver.isForeground.value) {
                refreshDashboardPing()
                delay(DASHBOARD_PING_REFRESH_INTERVAL_MS)
            }
        }
    }

    private fun stopDashboardPingUpdates() {
        dashboardPingRefreshJob?.cancel()
        dashboardPingRefreshJob = null
    }

    private suspend fun refreshDashboardPing() {
        if (_serviceStatus.value != Status.Started || !AppLifecycleObserver.isForeground.value) {
            return
        }
        val pingMs = withContext(Dispatchers.IO) {
            measurePublicDashboardLatency()
        }
        if (_serviceStatus.value == Status.Started && AppLifecycleObserver.isForeground.value) {
            updateState {
                copy(dashboardPingMs = pingMs)
            }
        }
    }

    private fun measurePublicDashboardLatency(): Int? {
        for (targetUrl in DASHBOARD_PUBLIC_PING_URLS) {
            val pingMs = runCatching {
                measureHttpLatency(targetUrl)
            }.getOrNull()
            if (pingMs != null) {
                return pingMs
            }
        }
        return null
    }

    private fun measureHttpLatency(targetUrl: String): Int? {
        val startedAt = System.nanoTime()
        val connection = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 3_000
            readTimeout = 3_000
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                null
            } else {
                runCatching { connection.inputStream.close() }
                ((System.nanoTime() - startedAt) / 1_000_000L).toInt().coerceAtLeast(1)
            }
        } finally {
            connection.disconnect()
        }
    }

    fun toggleCardSettingsDialog() {
        updateState {
            copy(showCardSettingsDialog = !showCardSettingsDialog)
        }
    }

    fun toggleCardVisibility(cardGroup: CardGroup) {
        // Profiles card cannot be disabled
        if (cardGroup == CardGroup.Profiles) {
            return
        }

        updateState {
            val newVisibleCards =
                if (visibleCards.contains(cardGroup)) {
                    visibleCards - cardGroup
                } else {
                    visibleCards + cardGroup
                }
            // Save disabled items to settings
            saveDisabledItems(newVisibleCards)
            // Also save the current order if not already saved (indicates user has configured dashboard)
            if (Settings.dashboardItemOrder.isBlank()) {
                saveItemOrder(cardOrder)
            }
            copy(visibleCards = newVisibleCards)
        }
    }

    fun closeCardSettingsDialog() {
        updateState {
            copy(showCardSettingsDialog = false)
        }
    }

    fun reorderCards(newOrder: List<CardGroup>) {
        updateState {
            saveItemOrder(newOrder)
            copy(cardOrder = newOrder)
        }
    }

    fun resetCardOrder() {
        // Clear saved settings to restore defaults
        Settings.dashboardItemOrder = ""
        Settings.dashboardDisabledItems = emptySet()

        updateState {
            copy(
                cardOrder = getDefaultItemOrder(),
                visibleCards = CardGroup.values().toSet(),
            )
        }
    }

    // Helper functions for serialization
    private fun getDefaultItemOrder() = listOf(
        CardGroup.UploadTraffic,
        CardGroup.DownloadTraffic,
        CardGroup.Debug,
        CardGroup.Connections,
        CardGroup.SystemProxy,
        CardGroup.ClashMode,
        CardGroup.Profiles,
    )

    private fun loadItemOrder(): List<CardGroup> {
        val savedOrder = Settings.dashboardItemOrder
        if (savedOrder.isBlank()) {
            return getDefaultItemOrder()
        }

        return try {
            val jsonArray = JSONArray(savedOrder)
            val order = mutableListOf<CardGroup>()

            for (i in 0 until jsonArray.length()) {
                val itemName = jsonArray.getString(i)
                stringToCardGroup(itemName)?.let { order.add(it) }
            }

            // Add any new items that aren't in the saved order
            val allItems = CardGroup.values().toSet()
            val savedItems = order.toSet()
            val newItems = allItems - savedItems

            order.addAll(newItems)
            order
        } catch (e: JSONException) {
            getDefaultItemOrder()
        }
    }

    private fun saveItemOrder(order: List<CardGroup>) {
        val jsonArray = JSONArray()
        order.forEach { item ->
            jsonArray.put(cardGroupToString(item))
        }
        Settings.dashboardItemOrder = jsonArray.toString()
    }

    private fun loadDisabledItems(): Set<CardGroup> {
        val savedDisabled = Settings.dashboardDisabledItems
        // Filter out Profiles from disabled items (it cannot be disabled)
        return savedDisabled.mapNotNull { stringToCardGroup(it) }
            .filter { it != CardGroup.Profiles }
            .toSet()
    }

    private fun loadSimpleAppsRouteState(): SimpleAppsRouteState =
        resolveSimpleAppsRouteState(
            perAppProxyEnabled = Settings.perAppProxyEnabled,
            selectedAppsCount = Settings.getEffectivePerAppProxyList().size,
            effectivePerAppProxyMode = Settings.getEffectivePerAppProxyMode(),
        )

    private fun saveDisabledItems(visibleCards: Set<CardGroup>) {
        val allItems = CardGroup.values().toSet()
        // Always ensure Profiles is in visibleCards (cannot be disabled)
        val actualVisibleCards = visibleCards + CardGroup.Profiles
        val disabledItems = allItems - actualVisibleCards
        Settings.dashboardDisabledItems = disabledItems.map { cardGroupToString(it) }.toSet()
    }

    private fun cardGroupToString(card: CardGroup): String = card.name

    private fun stringToCardGroup(name: String): CardGroup? = try {
        CardGroup.valueOf(name)
    } catch (e: IllegalArgumentException) {
        null
    }
}

internal fun resolveSimpleAppsRouteState(
    perAppProxyEnabled: Boolean,
    selectedAppsCount: Int,
    effectivePerAppProxyMode: Int,
): SimpleAppsRouteState {
    val routeMode = when {
        !perAppProxyEnabled || selectedAppsCount == 0 -> SimpleAppsRouteMode.AllApps
        effectivePerAppProxyMode == Settings.PER_APP_PROXY_INCLUDE -> SimpleAppsRouteMode.OnlySelected
        else -> SimpleAppsRouteMode.BypassSelected
    }
    return SimpleAppsRouteState(
        selectedAppsCount = selectedAppsCount,
        routeMode = routeMode,
    )
}
