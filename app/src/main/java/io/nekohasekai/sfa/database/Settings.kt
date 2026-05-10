package io.nekohasekai.sfa.database

import android.os.Build
import androidx.room.Room
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.bg.ProxyService
import io.nekohasekai.sfa.bg.VPNService
import io.nekohasekai.sfa.compose.screen.configuration.ClientConfigNormalizer
import io.nekohasekai.sfa.constant.Path
import io.nekohasekai.sfa.constant.ServiceMode
import io.nekohasekai.sfa.constant.SettingsKey
import io.nekohasekai.sfa.database.preference.KeyValueDatabase
import io.nekohasekai.sfa.database.preference.RoomPreferenceDataStore
import io.nekohasekai.sfa.ktx.boolean
import io.nekohasekai.sfa.ktx.int
import io.nekohasekai.sfa.ktx.long
import io.nekohasekai.sfa.ktx.string
import io.nekohasekai.sfa.ktx.stringSet
import java.io.File

object Settings {
    private val instance by lazy {
        Application.application.getDatabasePath(Path.SETTINGS_DATABASE_PATH).parentFile?.mkdirs()
        Room.databaseBuilder(
            Application.application,
            KeyValueDatabase::class.java,
            Path.SETTINGS_DATABASE_PATH,
        ).enableMultiInstanceInvalidation()
            .build()
    }
    val dataStore = RoomPreferenceDataStore(instance.keyValuePairDao())

    fun preload() {
        dataStore.preload()
    }

    var selectedProfile by dataStore.long(SettingsKey.SELECTED_PROFILE) { -1L }
    var serviceMode by dataStore.string(SettingsKey.SERVICE_MODE) { ServiceMode.NORMAL }
    var startedByUser by dataStore.boolean(SettingsKey.STARTED_BY_USER)

    var updateSource by dataStore.string(SettingsKey.UPDATE_SOURCE) { "github" }
    var checkUpdateEnabled by dataStore.boolean(SettingsKey.CHECK_UPDATE_ENABLED) { false }
    var updateCheckPrompted by dataStore.boolean(SettingsKey.UPDATE_CHECK_PROMPTED) { false }
    var updateTrack by dataStore.string(SettingsKey.UPDATE_TRACK) {
        val versionName = BuildConfig.VERSION_NAME.lowercase()
        if (versionName.contains("-alpha") ||
            versionName.contains("-beta") ||
            versionName.contains("-rc")
        ) {
            "beta"
        } else {
            "stable"
        }
    }
    var silentInstallEnabled by dataStore.boolean(SettingsKey.SILENT_INSTALL_ENABLED) { false }
    var silentInstallMethod by dataStore.string(SettingsKey.SILENT_INSTALL_METHOD) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "PACKAGE_INSTALLER"
        } else {
            "SHIZUKU"
        }
    }
    var fdroidMirrorUrl by dataStore.string(SettingsKey.FDROID_MIRROR_URL) { "https://f-droid.org/repo" }
    var fdroidCustomMirrors by dataStore.stringSet(SettingsKey.FDROID_CUSTOM_MIRRORS) { emptySet() }
    var autoUpdateEnabled by dataStore.boolean(SettingsKey.AUTO_UPDATE_ENABLED) { false }
    var dynamicNotification by dataStore.boolean(SettingsKey.DYNAMIC_NOTIFICATION) { true }
    var disableDeprecatedWarnings by dataStore.boolean(SettingsKey.DISABLE_DEPRECATED_WARNINGS) { false }
    var advancedModeEnabled by dataStore.boolean(SettingsKey.ADVANCED_MODE_ENABLED) { false }

    const val PER_APP_PROXY_DISABLED = 0
    const val PER_APP_PROXY_EXCLUDE = 1
    const val PER_APP_PROXY_INCLUDE = 2

    var autoRedirect by dataStore.boolean(SettingsKey.AUTO_REDIRECT) { false }
    var perAppProxyEnabled by dataStore.boolean(SettingsKey.PER_APP_PROXY_ENABLED) { false }
    var perAppProxyMode by dataStore.int(SettingsKey.PER_APP_PROXY_MODE) { PER_APP_PROXY_INCLUDE }
    var perAppProxyList by dataStore.stringSet(SettingsKey.PER_APP_PROXY_LIST) { emptySet() }
    var perAppProxyManagedMode by dataStore.boolean(SettingsKey.PER_APP_PROXY_MANAGED_MODE) { false }
    var perAppProxyManagedList by dataStore.stringSet(SettingsKey.PER_APP_PROXY_MANAGED_LIST) { emptySet() }

    const val PACKAGE_QUERY_MODE_SHIZUKU = "SHIZUKU"
    const val PACKAGE_QUERY_MODE_ROOT = "ROOT"
    var perAppProxyPackageQueryMode by dataStore.string(SettingsKey.PER_APP_PROXY_PACKAGE_QUERY_MODE) { PACKAGE_QUERY_MODE_SHIZUKU }

    fun getEffectivePerAppProxyMode(): Int = if (perAppProxyManagedMode) {
        PER_APP_PROXY_EXCLUDE
    } else {
        perAppProxyMode
    }

    fun getEffectivePerAppProxyList(): Set<String> = if (perAppProxyManagedMode) {
        perAppProxyManagedList
    } else {
        perAppProxyList
    }

    var allowBypass by dataStore.boolean(SettingsKey.ALLOW_BYPASS) { false }
    var systemProxyEnabled by dataStore.boolean(SettingsKey.SYSTEM_PROXY_ENABLED) { true }

    var privilegeSettingsEnabled by dataStore.boolean(SettingsKey.PRIVILEGE_SETTINGS_ENABLED) { false }
    var privilegeSettingsList by dataStore.stringSet(SettingsKey.PRIVILEGE_SETTINGS_LIST) { emptySet() }
    var privilegeSettingsInterfaceRenameEnabled by dataStore.boolean(
        SettingsKey.PRIVILEGE_SETTINGS_INTERFACE_RENAME_ENABLED,
    ) { false }
    var privilegeSettingsInterfacePrefix by dataStore.string(SettingsKey.PRIVILEGE_SETTINGS_INTERFACE_PREFIX) { "wlan" }

    var dashboardItemOrder by dataStore.string(SettingsKey.DASHBOARD_ITEM_ORDER) { "" }
    var dashboardDisabledItems by dataStore.stringSet(SettingsKey.DASHBOARD_DISABLED_ITEMS) { emptySet() }

    var cachedUpdateInfo by dataStore.string(SettingsKey.CACHED_UPDATE_INFO) { "" }
    var cachedApkPath by dataStore.string(SettingsKey.CACHED_APK_PATH) { "" }
    var cachedApkVersionCode by dataStore.int(SettingsKey.CACHED_APK_VERSION_CODE) { 0 }
    var lastShownUpdateVersion by dataStore.int(SettingsKey.LAST_SHOWN_UPDATE_VERSION) { 0 }
    var lastNotifiedUpdateVersion by dataStore.int(SettingsKey.LAST_NOTIFIED_UPDATE_VERSION) { 0 }
    var quickImportPrompted by dataStore.boolean(SettingsKey.QUICK_IMPORT_PROMPTED) { false }
    var provisioningInstallId by dataStore.string(SettingsKey.PROVISIONING_INSTALL_ID) { "" }
    var provisioningAccountId by dataStore.string(SettingsKey.PROVISIONING_ACCOUNT_ID) { "" }
    var provisioningManagedProfileId by dataStore.long(SettingsKey.PROVISIONING_MANAGED_PROFILE_ID) { -1L }
    var provisioningManagedProfileUrl by dataStore.string(SettingsKey.PROVISIONING_MANAGED_PROFILE_URL) { "" }
    var provisioningManagedProfileName by dataStore.string(SettingsKey.PROVISIONING_MANAGED_PROFILE_NAME) { "" }
    var provisioningSubscriptionStatus by dataStore.string(SettingsKey.PROVISIONING_SUBSCRIPTION_STATUS) { "" }
    var provisioningTrialEndsAt by dataStore.long(SettingsKey.PROVISIONING_TRIAL_ENDS_AT) { 0L }
    var provisioningPaidUntil by dataStore.long(SettingsKey.PROVISIONING_PAID_UNTIL) { 0L }
    var provisioningMonthlyPriceRub by dataStore.int(SettingsKey.PROVISIONING_MONTHLY_PRICE_RUB) { 200 }
    var provisioningPendingPaymentReturn by dataStore.boolean(SettingsKey.PROVISIONING_PENDING_PAYMENT_RETURN) { false }
    var provisioningPendingPaymentPaidUntil by dataStore.long(SettingsKey.PROVISIONING_PENDING_PAYMENT_PAID_UNTIL) { 0L }
    var provisioningBillingEmail by dataStore.string(SettingsKey.PROVISIONING_BILLING_EMAIL) { "" }
    var provisioningCanUseDiscountPromoCode by dataStore.boolean(SettingsKey.PROVISIONING_CAN_USE_DISCOUNT_PROMO_CODE) { false }
    var provisioningPendingDiscountPromoCode by dataStore.string(SettingsKey.PROVISIONING_PENDING_DISCOUNT_PROMO_CODE) { "" }
    var provisioningPromoPromptSkippedAccountIds by dataStore.stringSet(SettingsKey.PROVISIONING_PROMO_PROMPT_SKIPPED_ACCOUNT_IDS) { emptySet() }
    var provisioningFamilyRole by dataStore.string(SettingsKey.PROVISIONING_FAMILY_ROLE) { "" }
    var provisioningFamilyOwnerDisplayName by dataStore.string(SettingsKey.PROVISIONING_FAMILY_OWNER_DISPLAY_NAME) { "" }
    var provisioningFamilyMembersUsed by dataStore.int(SettingsKey.PROVISIONING_FAMILY_MEMBERS_USED) { 0 }
    var provisioningFamilyMemberSlots by dataStore.int(SettingsKey.PROVISIONING_FAMILY_MEMBER_SLOTS) { 0 }
    var provisioningCanPay by dataStore.boolean(SettingsKey.PROVISIONING_CAN_PAY) { true }

    fun serviceClass(): Class<*> = when (serviceMode) {
        ServiceMode.VPN -> VPNService::class.java
        else -> ProxyService::class.java
    }

    suspend fun rebuildServiceMode(): Boolean {
        var newMode = ServiceMode.NORMAL
        try {
            if (needVPNService()) {
                newMode = ServiceMode.VPN
            }
        } catch (_: Exception) {
        }
        if (serviceMode == newMode) {
            return false
        }
        serviceMode = newMode
        return true
    }

    private suspend fun needVPNService(): Boolean {
        val selectedProfileId = selectedProfile
        if (selectedProfileId == -1L) return false
        val profile = ProfileManager.get(selectedProfile) ?: return false
        val content = File(profile.typed.path).readText()
        return ClientConfigNormalizer.willUseVpn(content)
    }
}
