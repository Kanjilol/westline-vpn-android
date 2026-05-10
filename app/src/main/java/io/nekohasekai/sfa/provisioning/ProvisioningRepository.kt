package io.nekohasekai.sfa.provisioning

import android.os.Build
import android.provider.Settings as AndroidSettings
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.bg.UpdateProfileWork
import io.nekohasekai.sfa.compose.screen.configuration.ClientConfigNormalizer
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest
import java.util.Date
import java.util.UUID

private const val SHARED_SUBSCRIPTION_REFRESH_MIN_INTERVAL_MS = 60_000L

object ProvisioningRepository {
    private val backendClient by lazy { ProvisioningBackendClient() }
    private val sharedRefreshMutex = Mutex()
    private val _sessionSnapshot = MutableStateFlow(ProvisioningSnapshot())
    val sessionSnapshot: StateFlow<ProvisioningSnapshot> = _sessionSnapshot.asStateFlow()
    private val _sessionSnapshotLoaded = MutableStateFlow(false)
    val sessionSnapshotLoaded: StateFlow<Boolean> = _sessionSnapshotLoaded.asStateFlow()
    private var lastSharedSubscriptionRefreshAt: Long = 0L

    enum class ErrorContext {
        Refresh,
        Restore,
        Bootstrap,
        BillingPlans,
        SubscriptionManagement,
        Checkout,
        BotLink,
    }

    suspend fun loadSnapshot(): ProvisioningSnapshot {
        val status = Settings.provisioningSubscriptionStatus
        val accountId = Settings.provisioningAccountId.takeIf { it.isNotBlank() }
        val remoteUrl = Settings.provisioningManagedProfileUrl.takeIf { it.isNotBlank() }
        val profileName = Settings.provisioningManagedProfileName.takeIf { it.isNotBlank() }
        return publishSnapshot(
            ProvisioningSnapshot(
                state = inferState(status),
                accountId = accountId,
                profileName = profileName,
                remoteProfileUrl = remoteUrl,
                subscriptionStatus = parseStatus(status),
                trialEndsAt = Settings.provisioningTrialEndsAt.takeIf { it > 0L },
                paidUntil = Settings.provisioningPaidUntil.takeIf { it > 0L },
                priceRub = Settings.provisioningMonthlyPriceRub,
                hasRecoveryCode = !ProvisioningSecretsStore.getRecoveryCode().isNullOrBlank(),
                familyRole = parseFamilyRole(Settings.provisioningFamilyRole),
                familyOwnerDisplayName = Settings.provisioningFamilyOwnerDisplayName.takeIf { it.isNotBlank() },
                familyMembersUsed = Settings.provisioningFamilyMembersUsed,
                familyMemberSlots = Settings.provisioningFamilyMemberSlots,
                canPay = Settings.provisioningCanPay,
                canUseDiscountPromoCode = Settings.provisioningCanUseDiscountPromoCode,
            ),
        )
    }

    suspend fun refreshStatus(): ProvisioningSnapshot {
        return publishSnapshot(refreshProvisioningState(syncManagedProfile = true))
    }

    suspend fun refreshSubscriptionStateOnly(): ProvisioningSnapshot {
        return publishSnapshot(refreshProvisioningState(syncManagedProfile = false))
    }

    suspend fun ensureCachedSnapshotLoaded(): ProvisioningSnapshot {
        if (_sessionSnapshotLoaded.value) {
            return _sessionSnapshot.value
        }
        return loadSnapshot()
    }

    suspend fun refreshSharedSubscriptionState(
        force: Boolean = false,
        minimumIntervalMs: Long = SHARED_SUBSCRIPTION_REFRESH_MIN_INTERVAL_MS,
    ): ProvisioningSnapshot {
        ensureCachedSnapshotLoaded()
        val now = System.currentTimeMillis()
        if (!force && lastSharedSubscriptionRefreshAt > 0L && now - lastSharedSubscriptionRefreshAt < minimumIntervalMs) {
            return _sessionSnapshot.value
        }
        return sharedRefreshMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (
                !force &&
                lastSharedSubscriptionRefreshAt > 0L &&
                lockedNow - lastSharedSubscriptionRefreshAt < minimumIntervalMs
            ) {
                return@withLock _sessionSnapshot.value
            }
            refreshSubscriptionStateOnly().also {
                lastSharedSubscriptionRefreshAt = System.currentTimeMillis()
            }
        }
    }

    private fun publishSnapshot(snapshot: ProvisioningSnapshot): ProvisioningSnapshot {
        _sessionSnapshot.value = snapshot
        _sessionSnapshotLoaded.value = true
        return snapshot
    }

    private fun publishFamilyStatus(status: FamilyStatusResponse): ProvisioningSnapshot {
        persistFamilySnapshotFields(
            role = status.role,
            ownerDisplayName = status.owner?.displayName,
            membersUsed = status.memberSlotsUsed,
            memberSlots = status.memberSlots,
            canPay = status.canPay,
        )
        return publishSnapshot(mergeFamilyStatusIntoSnapshot(_sessionSnapshot.value, status))
    }

    private suspend fun refreshProvisioningState(syncManagedProfile: Boolean): ProvisioningSnapshot {
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: return clearSessionSnapshot()
        return try {
            val storedRemoteProfileUrl = canonicalManagedProfileUrl(Settings.provisioningManagedProfileUrl)
            val storedProfileName = storedManagedProfileName()
            if (
                syncManagedProfile &&
                storedRemoteProfileUrl.isNotBlank() &&
                managedProfileNeedsRepair(storedProfileName, storedRemoteProfileUrl)
            ) {
                syncManagedProfile(
                    profileName = storedProfileName,
                    remoteProfileUrl = storedRemoteProfileUrl,
                    sessionToken = sessionToken,
                )
            }
            val status = backendClient.subscriptionStatus(sessionToken)
            persistFamilySnapshotFields(
                role = status.familyRole,
                ownerDisplayName = status.familyOwnerDisplayName,
                membersUsed = status.familyMembersUsed,
                memberSlots = status.familyMemberSlots,
                canPay = status.canPay,
            )
            val remoteProfileUrl = canonicalManagedProfileUrl(Settings.provisioningManagedProfileUrl)
            val response = BootstrapResponse(
                accountId = status.accountId,
                sessionToken = sessionToken,
                recoveryCode = ProvisioningSecretsStore.getRecoveryCode().orEmpty(),
                remoteProfileUrl = remoteProfileUrl,
                profileName = status.profileName,
                subscriptionStatus = status.subscriptionStatus,
                trialEndsAt = status.trialEndsAt,
                paidUntil = status.paidUntil,
                priceRub = status.priceRub,
                canUseDiscountPromoCode = status.canUseDiscountPromoCode,
            )
            persistSession(response, keepExistingRecoveryCode = true)
            val profileName = if (
                syncManagedProfile &&
                managedProfileNeedsRepair(status.profileName, remoteProfileUrl)
            ) {
                syncManagedProfile(response).name
            } else {
                syncManagedProfileMetadata(
                    profileName = status.profileName,
                    remoteProfileUrl = remoteProfileUrl,
                )
                status.profileName
            }
            snapshotFromResponse(
                response = response,
                profileName = profileName,
                hasRecoveryCode = status.hasRecoveryCode,
                familyRole = status.familyRole,
                familyOwnerDisplayName = status.familyOwnerDisplayName,
                familyMembersUsed = status.familyMembersUsed,
                familyMemberSlots = status.familyMemberSlots,
                canPay = status.canPay,
                canUseDiscountPromoCode = status.canUseDiscountPromoCode,
            )
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            } else {
                throw error
            }
        }
    }

    suspend fun bootstrap(referralPromoCode: String? = null): ProvisioningSnapshot {
        ensureConfigured()
        val response = backendClient.bootstrap(
            BootstrapRequest(
                installId = installId(),
                deviceHash = deviceHash(),
                appVersion = BuildConfig.VERSION_NAME,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                referralPromoCode = referralPromoCode
                    ?.let(::normalizePromoCodeInput)
                    ?.takeIf { it.isNotBlank() },
            ),
        )
        persistSession(response)
        val profile = syncManagedProfile(response)
        return publishSnapshot(snapshotFromResponse(response, profile.name))
    }

    suspend fun recoverAccess(recoveryCode: String): ProvisioningSnapshot {
        val normalizedCode = recoveryCode.trim().uppercase()
        val currentRecoveryCode = ProvisioningSecretsStore.getRecoveryCode()
            ?.trim()
            ?.uppercase()
        val tryFastRepair = shouldAttemptSessionRepair(
            normalizedCode = normalizedCode,
            currentRecoveryCode = currentRecoveryCode,
            hasSessionToken = hasActiveSession(),
        )
        if (!tryFastRepair) {
            return restore(normalizedCode)
        }
        val repairedSnapshot = runCatching { repairManagedProfileFromSession() }.getOrNull()
        return if (repairedSnapshot != null && hasActiveProvisionedAccess(repairedSnapshot)) {
            repairedSnapshot
        } else {
            restore(normalizedCode)
        }
    }

    suspend fun restore(recoveryCode: String): ProvisioningSnapshot {
        ensureConfigured()
        val response = backendClient.restore(
            RestoreRequest(
                recoveryCode = recoveryCode.trim().uppercase(),
                installId = installId(),
                deviceHash = deviceHash(),
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            ),
        )
        persistSession(response)
        val profile = syncManagedProfile(response)
        return publishSnapshot(snapshotFromResponse(response, profile.name))
    }

    suspend fun createCheckoutUrl(): String {
        return createCheckoutUrl(planId = null, provider = null, payerEmail = null, discountPromoCode = null)
    }

    suspend fun createCheckoutUrl(
        planId: String?,
        provider: String?,
        payerEmail: String?,
        discountPromoCode: String?,
        autoRenew: Boolean = false,
    ): String {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        val status = runCatching { backendClient.subscriptionStatus(sessionToken) }.getOrNull()
        if (status?.canPay == false) {
            error("Продлить доступ может только владелец семьи.")
        }
        if (status?.canUseDiscountPromoCode == false) {
            Settings.provisioningCanUseDiscountPromoCode = false
            clearPendingDiscountPromoCode()
        } else if (status?.canUseDiscountPromoCode == true) {
            Settings.provisioningCanUseDiscountPromoCode = true
        }
        val normalizedDiscountPromoCode = if (status?.canUseDiscountPromoCode == false) {
            null
        } else {
            discountPromoCode
                ?.let(::normalizePromoCodeInput)
                ?.takeIf { it.isNotBlank() }
        }
        return try {
            val checkout = backendClient.createCheckout(
                sessionToken,
                CheckoutRequest(
                    provider = provider,
                    planId = planId,
                    payerEmail = payerEmail,
                    origin = CheckoutOrigin.MOBILE_APP,
                    discountPromoCode = normalizedDiscountPromoCode,
                    autoRenew = autoRenew,
                ),
            )
            if (!normalizedDiscountPromoCode.isNullOrBlank()) {
                clearPendingDiscountPromoCode()
            }
            checkout.paymentUrl ?: error("Этот способ оплаты нельзя открыть из приложения.")
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Checkout),
                )
            }
            throw error
        }
    }

    suspend fun subscriptionManagement(): SubscriptionManagementResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.subscriptionManagement(sessionToken)
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            }
            throw error
        }
    }

    suspend fun disableAutoRenew(): SubscriptionManagementResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.disableAutoRenew(sessionToken)
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            }
            throw error
        }
    }

    suspend fun billingPlans(): BillingPlansResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.billingPlans(sessionToken).also { response ->
                Settings.provisioningCanUseDiscountPromoCode = response.canUseDiscountPromoCode
                if (!response.canUseDiscountPromoCode) {
                    clearPendingDiscountPromoCode()
                }
            }
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            }
            throw error
        }
    }

    suspend fun previewDiscountPromoCode(discountPromoCode: String): BillingPromoPreviewResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        val normalizedCode = normalizePromoCodeInput(discountPromoCode)
        return try {
            backendClient.previewBillingPromo(
                sessionToken = sessionToken,
                request = PromoPreviewRequest(discountPromoCode = normalizedCode),
            )
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.BillingPlans),
                )
            }
            throw error
        }
    }

    suspend fun familyStatus(): FamilyStatusResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        ensureCachedSnapshotLoaded()
        return try {
            backendClient.familyStatus(sessionToken).also(::publishFamilyStatus)
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            }
            throw error
        }
    }

    suspend fun joinFamily(familyAccessCode: String): ProvisioningSnapshot {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        val response = backendClient.joinFamily(
            sessionToken,
            FamilyJoinRequest(
                familyAccessCode = familyAccessCode.trim().uppercase(),
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            ),
        )
        persistSession(response, keepExistingRecoveryCode = true)
        val profile = syncManagedProfile(response)
        return publishSnapshot(snapshotFromResponse(response, profile.name))
    }

    suspend fun leaveFamily(): FamilyStatusResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return backendClient.leaveFamily(sessionToken).also(::publishFamilyStatus)
    }

    suspend fun rotateFamilyAccessKey(): FamilyStatusResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return backendClient.rotateFamilyAccessKey(sessionToken).also(::publishFamilyStatus)
    }

    suspend fun setFamilyMemberDisplayName(memberId: String, displayName: String): FamilyStatusResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return backendClient.setFamilyMemberDisplayName(
            sessionToken = sessionToken,
            memberId = memberId,
            request = FamilySetDisplayNameRequest(displayName = displayName),
        ).also(::publishFamilyStatus)
    }

    suspend fun kickFamilyMember(memberId: String): FamilyStatusResponse {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return backendClient.kickFamilyMember(sessionToken, memberId).also(::publishFamilyStatus)
    }

    suspend fun createTelegramBotStartUrl(): String {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.createTelegramBotLink(sessionToken).startUrl
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.BotLink),
                )
            }
            throw error
        }
    }

    suspend fun createTelegramSupportStartUrl(): String {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.createTelegramSupportBotLink(sessionToken).startUrl
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.BotLink),
                )
            }
            throw error
        }
    }

    fun hasActiveSession(): Boolean = ProvisioningSecretsStore.getSessionToken() != null

    suspend fun fetchRemoteConfig(url: String): String {
        if (!isManagedRemoteUrl(url)) {
            error("Unsupported managed profile URL")
        }
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: error("No active provisioning session")
        return try {
            backendClient.fetchManagedProfile(url, sessionToken)
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            }
            throw error
        }
    }

    fun getRecoveryCode(): String? = ProvisioningSecretsStore.getRecoveryCode()

    fun pendingDiscountPromoCode(): String =
        Settings.provisioningPendingDiscountPromoCode

    fun rememberPendingDiscountPromoCode(rawCode: String) {
        Settings.provisioningPendingDiscountPromoCode = normalizePromoCodeInput(rawCode)
    }

    fun clearPendingDiscountPromoCode() {
        Settings.provisioningPendingDiscountPromoCode = ""
    }

    fun markDiscountPromoPromptSkipped(accountId: String?) {
        val normalizedAccountId = accountId.orEmpty()
        if (normalizedAccountId.isNotBlank()) {
            Settings.provisioningPromoPromptSkippedAccountIds =
                Settings.provisioningPromoPromptSkippedAccountIds + normalizedAccountId
        }
        clearPendingDiscountPromoCode()
    }

    fun shouldShowDiscountPromoPrompt(snapshot: ProvisioningSnapshot): Boolean =
        shouldShowDiscountPromoPrompt(
            canUseDiscountPromoCode = snapshot.canUseDiscountPromoCode,
            accountId = snapshot.accountId,
            skippedAccountIds = Settings.provisioningPromoPromptSkippedAccountIds,
        )

    fun userFacingErrorMessage(
        error: Throwable?,
        context: ErrorContext,
    ): String = userFacingErrorMessage(error?.message, context)

    fun userFacingErrorMessage(
        rawMessage: String?,
        context: ErrorContext,
    ): String {
        val message = rawMessage?.trim().orEmpty()
        if (message.isBlank()) {
            return defaultErrorMessage(context)
        }
        if (isInternalProvisioningError(message)) {
            return defaultErrorMessage(context)
        }
        if (isAccessCodeNotFoundError(message, context)) {
            return localizedString(R.string.simple_access_code_not_found)
        }
        if (message.contains("Subscription is inactive", ignoreCase = true)) {
            return localizedString(R.string.simple_subscription_expired)
        }
        if (
            message.contains("Invalid session", ignoreCase = true) ||
            message.contains("Session expired", ignoreCase = true) ||
            message.contains("Missing bearer token", ignoreCase = true)
        ) {
            return localizedString(R.string.simple_access_session_expired)
        }
        if (message.contains("Stop VPN before loading plans", ignoreCase = true)) {
            return localizedString(R.string.simple_paywall_stop_vpn_required)
        }
        if (looksLikeNetworkError(message)) {
            return if (context == ErrorContext.BillingPlans || context == ErrorContext.Checkout) {
                localizedString(R.string.simple_paywall_network_error)
            } else {
                localizedString(R.string.simple_backend_error)
            }
        }
        return message
    }

    internal fun isAccessCodeNotFoundError(message: String, context: ErrorContext): Boolean =
        context == ErrorContext.Restore &&
            (
                message.contains("Access code not found", ignoreCase = true) ||
                    message.contains("Recovery code not found", ignoreCase = true)
                )

    fun isManagedRemoteUrl(url: String): Boolean {
        val normalizedUrl = url.trim()
        val savedUrl = Settings.provisioningManagedProfileUrl.trim()
        if (savedUrl.isNotBlank() && normalizedUrl == savedUrl) {
            return true
        }
        val baseUrl = BuildConfig.PROVISIONING_BASE_URL.trimEnd('/')
        return baseUrl.isNotBlank() && normalizedUrl == "$baseUrl/v1/mobile/profile/current"
    }

    suspend fun clearManagedProfileIfMissing(): ProvisioningSnapshot {
        val profileId = Settings.provisioningManagedProfileId
        if (profileId != -1L && ProfileManager.get(profileId) == null) {
            Settings.provisioningManagedProfileId = -1L
        }
        return loadSnapshot()
    }

    suspend fun repairManagedProfileFromSession(): ProvisioningSnapshot {
        ensureConfigured()
        val sessionToken = ProvisioningSecretsStore.getSessionToken()
            ?: return clearSessionSnapshot(
                lastError = defaultErrorMessage(ErrorContext.Refresh),
            )
        return try {
            val remoteProfileUrl = canonicalManagedProfileUrl(Settings.provisioningManagedProfileUrl)
            if (remoteProfileUrl.isNotBlank()) {
                syncManagedProfile(
                    profileName = storedManagedProfileName(),
                    remoteProfileUrl = remoteProfileUrl,
                    sessionToken = sessionToken,
                )
            }
            refreshStatus()
        } catch (error: ProvisioningBackendException) {
            if (error.isProvisioningSessionInvalid()) {
                clearSessionSnapshot(
                    lastError = userFacingErrorMessage(error, ErrorContext.Refresh),
                )
            } else {
                throw error
            }
        }
    }

    private suspend fun syncManagedProfile(response: BootstrapResponse): Profile {
        return syncManagedProfile(
            profileName = response.profileName,
            remoteProfileUrl = response.remoteProfileUrl,
            sessionToken = response.sessionToken,
        )
    }

    private suspend fun syncManagedProfile(
        profileName: String,
        remoteProfileUrl: String,
        sessionToken: String,
    ): Profile {
        val fetchedConfigContent = backendClient.fetchManagedProfile(
            url = remoteProfileUrl,
            sessionToken = sessionToken,
        )
        val configContent = ClientConfigNormalizer.normalizeManaged(fetchedConfigContent)
        Libbox.checkConfig(configContent)
        val existingProfile = managedProfile()
        val profile = existingProfile ?: Profile(
            name = profileName,
            typed = TypedProfile().apply {
                type = TypedProfile.Type.Remote
            },
        ).apply {
            userOrder = ProfileManager.nextOrder()
        }

        val typed = profile.typed
        typed.type = TypedProfile.Type.Remote
        typed.remoteURL = remoteProfileUrl
        typed.autoUpdate = true
        typed.autoUpdateInterval = 60
        typed.lastUpdated = Date()

        if (typed.path.isBlank()) {
            val configDirectory = File(Application.application.filesDir, "configs").also { it.mkdirs() }
            val fileId = ProfileManager.nextFileID()
            typed.path = File(configDirectory, "$fileId.json").path
        }

        val configFile = File(typed.path)
        configFile.parentFile?.mkdirs()
        writeConfigSafely(configFile, configContent)
        typed.lastUpdated = Date()
        profile.name = profileName

        val syncedProfile = if (existingProfile == null) {
            val created = ProfileManager.create(profile, andSelect = true)
            Settings.provisioningManagedProfileId = created.id
            created
        } else {
            ProfileManager.update(profile)
            Settings.selectedProfile = profile.id
            Settings.provisioningManagedProfileId = profile.id
            profile
        }
        UpdateProfileWork.reconfigureUpdater()
        return syncedProfile
    }

    private suspend fun managedProfile(): Profile? {
        val managedId = Settings.provisioningManagedProfileId
        if (managedId != -1L) {
            return ProfileManager.get(managedId)
        }
        val url = Settings.provisioningManagedProfileUrl
        if (url.isBlank()) {
            return null
        }
        return ProfileManager.list().firstOrNull {
            it.typed.type == TypedProfile.Type.Remote && it.typed.remoteURL == url
        }?.also {
            Settings.provisioningManagedProfileId = it.id
        }
    }

    private suspend fun syncManagedProfileMetadata(
        profileName: String,
        remoteProfileUrl: String,
    ) {
        val profile = managedProfile() ?: return
        var changed = false
        if (profile.name != profileName) {
            profile.name = profileName
            changed = true
        }
        if (profile.typed.remoteURL != remoteProfileUrl) {
            profile.typed.remoteURL = remoteProfileUrl
            changed = true
        }
        if (changed) {
            ProfileManager.update(profile)
        }
    }

    private fun storedManagedProfileName(): String =
        Settings.provisioningManagedProfileName
            .takeIf { it.isNotBlank() }
            ?: Application.application.getString(R.string.app_name)

    private suspend fun managedProfileNeedsRepair(
        expectedProfileName: String,
        expectedRemoteProfileUrl: String,
    ): Boolean {
        val profile = managedProfile() ?: return true
        val typed = profile.typed
        if (typed.type != TypedProfile.Type.Remote) {
            return true
        }
        if (profile.name != expectedProfileName || typed.remoteURL != expectedRemoteProfileUrl) {
            return true
        }
        if (typed.path.isBlank()) {
            return true
        }
        val configFile = File(typed.path)
        if (!configFile.isFile) {
            return true
        }
        val configContent = runCatching { configFile.readText() }.getOrNull()?.trim().orEmpty()
        if (configContent.isBlank() || configContent == "{}") {
            return true
        }
        return runCatching {
            Libbox.checkConfig(configContent)
            false
        }.getOrElse { true }
    }

    private fun writeConfigSafely(
        configFile: File,
        configContent: String,
    ) {
        val tempFile = File(configFile.parentFile, "${configFile.name}.tmp")
        val backupFile = File(configFile.parentFile, "${configFile.name}.bak")
        if (configFile.exists()) {
            runCatching {
                configFile.copyTo(backupFile, overwrite = true)
            }
        }
        tempFile.writeText(configContent)
        if (configFile.exists() && !configFile.delete()) {
            tempFile.delete()
            error("Failed to replace managed profile config")
        }
        if (!tempFile.renameTo(configFile)) {
            tempFile.copyTo(configFile, overwrite = true)
            tempFile.delete()
        }
        if (backupFile.exists()) {
            backupFile.delete()
        }
    }

    private fun persistSession(response: BootstrapResponse, keepExistingRecoveryCode: Boolean = false) {
        val previousAccountId = Settings.provisioningAccountId
        Settings.provisioningAccountId = response.accountId
        Settings.provisioningManagedProfileUrl = response.remoteProfileUrl
        Settings.provisioningManagedProfileName = response.profileName
        Settings.provisioningSubscriptionStatus = response.subscriptionStatus.name
        Settings.provisioningTrialEndsAt = response.trialEndsAt ?: 0L
        Settings.provisioningPaidUntil = response.paidUntil ?: 0L
        Settings.provisioningMonthlyPriceRub = response.priceRub
        Settings.provisioningCanUseDiscountPromoCode = response.canUseDiscountPromoCode
        if (previousAccountId.isNotBlank() && previousAccountId != response.accountId) {
            clearPendingDiscountPromoCode()
            clearFamilySnapshotFields()
        }
        if (!response.canUseDiscountPromoCode) {
            clearPendingDiscountPromoCode()
        }
        ProvisioningSecretsStore.setSessionToken(response.sessionToken)
        if (!keepExistingRecoveryCode || ProvisioningSecretsStore.getRecoveryCode().isNullOrBlank()) {
            ProvisioningSecretsStore.setRecoveryCode(response.recoveryCode)
        }
    }

    private fun snapshotFromResponse(
        response: BootstrapResponse,
        profileName: String = response.profileName,
        hasRecoveryCode: Boolean = true,
        familyRole: FamilyRole = FamilyRole.NONE,
        familyOwnerDisplayName: String? = null,
        familyMembersUsed: Int = 0,
        familyMemberSlots: Int = 0,
        canPay: Boolean = true,
        canUseDiscountPromoCode: Boolean = response.canUseDiscountPromoCode,
    ): ProvisioningSnapshot = ProvisioningSnapshot(
        state = inferState(response.subscriptionStatus.name),
        accountId = response.accountId,
        profileName = profileName,
        remoteProfileUrl = response.remoteProfileUrl,
        subscriptionStatus = response.subscriptionStatus,
        trialEndsAt = response.trialEndsAt,
        paidUntil = response.paidUntil,
        priceRub = response.priceRub,
        hasRecoveryCode = hasRecoveryCode,
        familyRole = familyRole,
        familyOwnerDisplayName = familyOwnerDisplayName,
        familyMembersUsed = familyMembersUsed,
        familyMemberSlots = familyMemberSlots,
        canPay = canPay,
        canUseDiscountPromoCode = canUseDiscountPromoCode,
    )

    private fun persistFamilySnapshotFields(
        role: FamilyRole,
        ownerDisplayName: String?,
        membersUsed: Int,
        memberSlots: Int,
        canPay: Boolean,
    ) {
        Settings.provisioningFamilyRole = role.name
        Settings.provisioningFamilyOwnerDisplayName = ownerDisplayName.orEmpty()
        Settings.provisioningFamilyMembersUsed = membersUsed.coerceAtLeast(0)
        Settings.provisioningFamilyMemberSlots = memberSlots.coerceAtLeast(0)
        Settings.provisioningCanPay = canPay
    }

    private fun clearFamilySnapshotFields() {
        persistFamilySnapshotFields(
            role = FamilyRole.NONE,
            ownerDisplayName = null,
            membersUsed = 0,
            memberSlots = 0,
            canPay = true,
        )
    }

    private fun clearSessionSnapshot(lastError: String? = null): ProvisioningSnapshot {
        Settings.provisioningAccountId = ""
        Settings.provisioningManagedProfileUrl = ""
        Settings.provisioningManagedProfileName = ""
        Settings.provisioningSubscriptionStatus = ""
        Settings.provisioningTrialEndsAt = 0L
        Settings.provisioningPaidUntil = 0L
        Settings.provisioningManagedProfileId = -1L
        Settings.provisioningCanUseDiscountPromoCode = false
        clearFamilySnapshotFields()
        clearPendingDiscountPromoCode()
        ProvisioningSecretsStore.clearSessionToken()
        return publishSnapshot(
            ProvisioningSnapshot(
                priceRub = Settings.provisioningMonthlyPriceRub,
                hasRecoveryCode = !ProvisioningSecretsStore.getRecoveryCode().isNullOrBlank(),
                lastError = lastError,
            ),
        )
    }

    private fun ProvisioningBackendException.isProvisioningSessionInvalid(): Boolean =
        this is ProvisioningUnauthorizedException

    private fun inferState(status: String): ProvisioningState = when (status.uppercase()) {
        RemoteSubscriptionStatus.TRIALING.name -> ProvisioningState.TrialActive
        RemoteSubscriptionStatus.ACTIVE.name -> ProvisioningState.PaidActive
        RemoteSubscriptionStatus.EXPIRED.name,
        RemoteSubscriptionStatus.PAYMENT_REQUIRED.name,
        -> ProvisioningState.Expired

        else -> if (Settings.provisioningAccountId.isNotBlank()) ProvisioningState.Error else ProvisioningState.Anonymous
    }

    private fun parseStatus(status: String): RemoteSubscriptionStatus? = runCatching {
        RemoteSubscriptionStatus.valueOf(status.uppercase())
    }.getOrNull()

    private fun parseFamilyRole(role: String): FamilyRole = runCatching {
        FamilyRole.valueOf(role.uppercase())
    }.getOrDefault(FamilyRole.NONE)

    private fun canonicalManagedProfileUrl(currentUrl: String): String {
        val baseUrl = BuildConfig.PROVISIONING_BASE_URL.trimEnd('/')
        if (baseUrl.isBlank()) {
            return currentUrl.ifBlank { "/v1/mobile/profile/current" }
        }
        val currentProfileUrl = "$baseUrl/v1/mobile/profile/current"
        if (currentUrl.isBlank()) {
            return currentProfileUrl
        }
        return if (currentUrl.contains("/v1/mobile/profile/current")) {
            currentProfileUrl
        } else {
            currentUrl
        }
    }

    private fun installId(): String {
        val existing = Settings.provisioningInstallId
        if (existing.isNotBlank()) {
            return existing
        }
        return UUID.randomUUID().toString().also {
            Settings.provisioningInstallId = it
        }
    }

    private fun deviceHash(): String {
        val androidId = AndroidSettings.Secure.getString(
            Application.application.contentResolver,
            AndroidSettings.Secure.ANDROID_ID,
        ).orEmpty()
        val raw = "${Application.application.packageName}|$androidId|${Build.BRAND}|${Build.MODEL}"
        return sha256(raw)
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun ensureConfigured() {
        check(backendClient.isConfigured()) {
            "Set PROVISIONING_BASE_URL in local.properties before using auto provisioning."
        }
    }

    private fun defaultErrorMessage(context: ErrorContext): String {
        return when (context) {
            ErrorContext.Refresh -> localizedString(R.string.simple_refresh_failed)
            ErrorContext.Restore -> localizedString(R.string.simple_restore_failed)
            ErrorContext.Bootstrap -> localizedString(R.string.simple_bootstrap_failed)
            ErrorContext.BillingPlans -> localizedString(R.string.simple_paywall_unavailable_description)
            ErrorContext.SubscriptionManagement -> localizedString(R.string.simple_subscription_management_failed)
            ErrorContext.Checkout -> localizedString(R.string.simple_checkout_failed)
            ErrorContext.BotLink -> localizedString(R.string.simple_bot_link_failed)
        }
    }

    private fun localizedString(resId: Int): String = Application.application.getString(resId)

    private fun looksLikeNetworkError(message: String): Boolean =
        message.contains("Unable to resolve host", ignoreCase = true) ||
            message.contains("No address associated with hostname", ignoreCase = true) ||
            message.contains("Failed to connect", ignoreCase = true) ||
            message.contains("Unable to connect", ignoreCase = true) ||
            message.contains("Network is unreachable", ignoreCase = true) ||
            message.contains("timeout", ignoreCase = true) ||
            message.contains("timed out", ignoreCase = true)

    private fun isInternalProvisioningError(message: String): Boolean =
        message.startsWith("app/simplebox/backend/") ||
            message.contains("Serializer for class", ignoreCase = true) ||
            message.contains("NoClassDefFoundError", ignoreCase = true) ||
            message.contains("ClassNotFoundException", ignoreCase = true) ||
            message.contains("kotlinx.serialization", ignoreCase = true) ||
            message == "No active provisioning session"
}

internal fun mergeFamilyStatusIntoSnapshot(
    snapshot: ProvisioningSnapshot,
    status: FamilyStatusResponse,
): ProvisioningSnapshot {
    val subscriptionStatus = status.subscriptionStatus ?: snapshot.subscriptionStatus
    return snapshot.copy(
        state = subscriptionStatus?.let(::provisioningStateForStatus) ?: snapshot.state,
        subscriptionStatus = subscriptionStatus,
        trialEndsAt = status.trialEndsAt ?: snapshot.trialEndsAt,
        paidUntil = status.paidUntil ?: snapshot.paidUntil,
        familyRole = status.role,
        familyOwnerDisplayName = status.owner?.displayName ?: snapshot.familyOwnerDisplayName,
        familyMembersUsed = status.memberSlotsUsed,
        familyMemberSlots = status.memberSlots,
        canPay = status.canPay,
    )
}

private fun provisioningStateForStatus(status: RemoteSubscriptionStatus): ProvisioningState =
    when (status) {
        RemoteSubscriptionStatus.TRIALING -> ProvisioningState.TrialActive
        RemoteSubscriptionStatus.ACTIVE -> ProvisioningState.PaidActive
        RemoteSubscriptionStatus.EXPIRED,
        RemoteSubscriptionStatus.PAYMENT_REQUIRED,
        -> ProvisioningState.Expired
    }
