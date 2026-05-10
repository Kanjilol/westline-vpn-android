package io.nekohasekai.sfa.compose.screen.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.bg.ServiceConnection
import io.nekohasekai.sfa.compose.base.SelectableMessageDialog
import io.nekohasekai.sfa.compose.navigation.FAMILY_ACCESS_ROUTE
import io.nekohasekai.sfa.compose.navigation.SETTINGS_ABOUT_ROUTE
import io.nekohasekai.sfa.compose.navigation.Screen
import io.nekohasekai.sfa.compose.navigation.SUBSCRIPTION_MANAGEMENT_ROUTE
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassTextField
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.ktx.clipboardText
import io.nekohasekai.sfa.ktx.launchCustomTab
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.ProvisioningRestoreUseCase
import io.nekohasekai.sfa.provisioning.ProvisioningStatusCopy
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.provisioning.resolveProvisioningStatusPresentation
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.utils.HookModuleUpdateNotifier
import io.nekohasekai.sfa.utils.HookStatusClient
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    advancedModeEnabled: Boolean,
    onAdvancedModeChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasUpdate by UpdateState.hasUpdate
    val hookStatus by HookStatusClient.status.collectAsState()
    val hasPendingPrivilegeDowngrade = HookModuleUpdateNotifier.isDowngrade(hookStatus)
    val hasPendingPrivilegeUpdate = HookModuleUpdateNotifier.isUpgrade(hookStatus)
    LaunchedEffect(Unit) {
        HookStatusClient.refresh()
    }

    val showLegacyAdvanced = false
    if (!showLegacyAdvanced) {
        SimpleSettingsContent(
            navController = navController,
            onOpenBilling = {
                navController.navigate(SUBSCRIPTION_MANAGEMENT_ROUTE) {
                    launchSingleTop = true
                }
            },
        )
        return
    }

    OverrideTopBar {
        TopAppBar(
            title = { Text(stringResource(R.string.title_settings)) },
        )
    }

    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        // General Settings Group
        Card(
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ) {
            Column {
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.title_app_settings),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        if (hasUpdate) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier =
                    Modifier
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .clickable { navController.navigate("settings/app") },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.core),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    modifier =
                    Modifier
                        .clickable { navController.navigate("settings/core") },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.service),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    modifier = Modifier.clickable { navController.navigate("settings/service") },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.profile_override),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.FilterAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    modifier =
                    Modifier
                        .clickable { navController.navigate("settings/profile_override") },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.privilege_settings),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        if (hasPendingPrivilegeDowngrade) {
                            Badge(containerColor = MaterialTheme.colorScheme.error)
                        } else if (hasPendingPrivilegeUpdate) {
                            Badge(containerColor = Color(0xFFFFC107))
                        }
                    },
                    modifier =
                    Modifier
                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .clickable { navController.navigate("settings/privilege") },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )
            }
        }

        // About Section
        Text(
            text = stringResource(R.string.about),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )

        Card(
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ) {
            Column {
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.error_deprecated_documentation),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    modifier =
                    Modifier
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .clickable {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            intent.data = android.net.Uri.parse("https://sing-box.sagernet.org/")
                            context.startActivity(intent)
                        },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.source_code),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    modifier =
                    Modifier
                        .clickable {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            intent.data =
                                android.net.Uri.parse("https://github.com/SagerNet/sing-box-for-android")
                            context.startActivity(intent)
                        },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )

                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.sponsor),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    modifier =
                    Modifier
                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .clickable {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            intent.data = android.net.Uri.parse("https://sekai.icu/sponsors/")
                            context.startActivity(intent)
                        },
                    colors =
                    ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleSettingsContent(
    navController: NavController,
    onOpenBilling: () -> Unit,
) {
    SimplePremiumTheme {
        OverrideTopBar {}

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val snapshot by ProvisioningRepository.sessionSnapshot.collectAsState()
        val snapshotLoaded by ProvisioningRepository.sessionSnapshotLoaded.collectAsState()
        var restoreSheetVisible by remember { mutableStateOf(false) }
        var recoverySheetVisible by remember { mutableStateOf(false) }
        var recoveryCodeInput by remember { mutableStateOf("") }
        var provisioningError by remember { mutableStateOf<String?>(null) }
        var restoreInProgress by remember { mutableStateOf(false) }
        suspend fun refreshAccessSnapshot(force: Boolean = false) {
            runCatching {
                withContext(Dispatchers.IO) {
                    ProvisioningRepository.ensureCachedSnapshotLoaded()
                    ProvisioningRepository.refreshSharedSubscriptionState(force = force)
                }
            }.onFailure { error ->
                val fallbackSnapshot = withContext(Dispatchers.IO) {
                    ProvisioningRepository.ensureCachedSnapshotLoaded()
                }
                val shouldShowRefreshError =
                    fallbackSnapshot.state == ProvisioningState.Anonymous || fallbackSnapshot.state == ProvisioningState.Error
                if (shouldShowRefreshError) {
                    provisioningError =
                        ProvisioningRepository.userFacingErrorMessage(
                            error,
                            ProvisioningRepository.ErrorContext.Refresh,
                        )
                }
            }
        }

        LaunchedEffect(Unit) {
            refreshAccessSnapshot()
        }

        DisposableEffect(context) {
            val connection = ServiceConnection(
                context,
                object : ServiceConnection.Callback {
                    override fun onServiceStatusChanged(status: Status) {
                        scope.launch {
                            if (status == Status.Stopped) {
                                refreshAccessSnapshot(force = true)
                            }
                        }
                    }
                },
            )
            connection.connect()
            onDispose {
                connection.disconnect()
            }
        }

        val visibleSnapshot = if (restoreInProgress) {
            snapshot.copy(state = ProvisioningState.Restoring, lastError = null)
        } else {
            snapshot
        }
        SimplePremiumScreenBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.simple_premium_access_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SimpleGlassIconButton(
                            modifier = Modifier.padding(start = 12.dp),
                            onClick = { navController.navigateUp() },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.content_description_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                SimpleAccessHubCard(
                    snapshot = visibleSnapshot,
                    statusTextOverride = if (!snapshotLoaded) {
                        stringResource(R.string.simple_initial_access_title)
                    } else {
                        null
                    },
                    onShowRecoveryCode = {
                        recoverySheetVisible = true
                    },
                    onRestoreAccess = {
                        restoreSheetVisible = true
                    },
                    onOpenBilling = {
                        if (shouldBlockFamilyMemberPayment(visibleSnapshot)) {
                            provisioningError = context.getString(R.string.simple_family_member_payment_blocked)
                        } else {
                            onOpenBilling()
                        }
                    },
                )
                SimpleFamilyAccessCard(
                    snapshot = visibleSnapshot,
                    onOpenFamily = {
                        navController.navigate(FAMILY_ACCESS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                )
                SimpleCommunityCard(
                    onOpenChannel = {
                        openTelegramLink(context, WestlineAppInfo.channelUrl)
                    },
                    onOpenBot = {
                        scope.launch {
                            val botUrl = runCatching {
                                withContext(Dispatchers.IO) {
                                    if (!ProvisioningRepository.hasActiveSession()) {
                                        WestlineAppInfo.botUrl
                                    } else {
                                        ProvisioningRepository.createTelegramBotStartUrl()
                                    }
                                }
                            }.getOrElse { error ->
                                Toast.makeText(
                                    context,
                                    ProvisioningRepository.userFacingErrorMessage(
                                        error,
                                        ProvisioningRepository.ErrorContext.BotLink,
                                    ),
                                    Toast.LENGTH_LONG,
                                ).show()
                                return@launch
                            }
                            openTelegramLink(context, botUrl)
                        }
                    },
                )
                SimpleSupportCard(
                    onOpenSupport = {
                        scope.launch {
                            val supportUrl = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (!ProvisioningRepository.hasActiveSession()) {
                                        WestlineAppInfo.supportBotUrl
                                    } else {
                                        ProvisioningRepository.createTelegramSupportStartUrl()
                                    }
                                }.getOrDefault(WestlineAppInfo.supportBotUrl)
                            }
                            openTelegramLink(context, supportUrl)
                        }
                    },
                )
                TextButton(
                    onClick = { navController.navigate(SETTINGS_ABOUT_ROUTE) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.simple_about_bottom_action),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        if (recoverySheetVisible) {
            ModalBottomSheet(
                onDismissRequest = { recoverySheetVisible = false },
                containerColor = Color(0xFF10161F),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                scrimColor = Color(0xCC030509),
                dragHandle = null,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SimpleGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        active = visibleSnapshot.hasRecoveryCode,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
                    ) {
                        SimpleSectionEyebrow(text = stringResource(R.string.simple_recovery_code_title))
                        Text(
                            text = ProvisioningRepository.getRecoveryCode() ?: stringResource(R.string.simple_recovery_code_missing),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.simple_premium_recovery_caption),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        SimplePremiumPrimaryButton(
                            text = stringResource(R.string.simple_access_show_recovery_code),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = visibleSnapshot.hasRecoveryCode,
                            onClick = {
                                val code = ProvisioningRepository.getRecoveryCode()
                                if (!code.isNullOrBlank()) {
                                    clipboardText = code
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.simple_access_show_recovery_code),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    }
                }
            }
        }

        if (restoreSheetVisible) {
            ModalBottomSheet(
                onDismissRequest = { restoreSheetVisible = false },
                containerColor = Color(0xFF10161F),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                scrimColor = Color(0xCC030509),
                dragHandle = null,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SimpleGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        active = visibleSnapshot.state == ProvisioningState.Restoring,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
                    ) {
                        SimpleSectionEyebrow(text = stringResource(R.string.simple_restore_access_title))
                        Text(
                            text = stringResource(R.string.simple_restore_access_description),
                            style = MaterialTheme.typography.bodyLarge,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        SimpleGlassTextField(
                            value = recoveryCodeInput,
                            onValueChange = { recoveryCodeInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.simple_recovery_code_title)) },
                            placeholder = { Text(stringResource(R.string.simple_premium_restore_placeholder)) },
                        )
                        SimplePremiumPrimaryButton(
                            text = stringResource(R.string.simple_action_restore_access),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = recoveryCodeInput.isNotBlank() && visibleSnapshot.state != ProvisioningState.Restoring,
                            onClick = {
                                scope.launch {
                                    provisioningError = null
                                    restoreInProgress = true
                                    val result = withContext(Dispatchers.IO) {
                                        ProvisioningRestoreUseCase.restore(recoveryCodeInput)
                                    }
                                    restoreInProgress = false
                                    if (result.isSuccess) {
                                        provisioningError = null
                                        restoreSheetVisible = false
                                        recoveryCodeInput = ""
                                    } else {
                                        provisioningError = result.errorMessage
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        provisioningError?.let { message ->
            AlertDialog(
                onDismissRequest = { provisioningError = null },
                title = { Text(stringResource(R.string.error_title)) },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = { provisioningError = null }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}

@Composable
private fun SimpleAccessHubCard(
    snapshot: ProvisioningSnapshot,
    statusTextOverride: String? = null,
    onShowRecoveryCode: () -> Unit,
    onRestoreAccess: () -> Unit,
    onOpenBilling: () -> Unit,
) {
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val detailText = statusTextOverride ?: formatProvisioningStatusText(
        snapshot = snapshot,
        dateFormatter = dateFormatter,
        restoreOnlyVariant = BuildConfig.RESTORE_ONLY_VARIANT,
        anonymousResId = R.string.simple_subscription_none,
        context = LocalContext.current,
    )

    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        active = snapshot.state == ProvisioningState.PaidActive || snapshot.state == ProvisioningState.TrialActive,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
    ) {
        Text(
            text = detailText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        SimplePremiumPrimaryButton(
            text = stringResource(R.string.simple_subscription_manage),
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenBilling,
        )
        if (snapshot.hasRecoveryCode) {
            SimpleGlassActionButton(
                text = stringResource(R.string.simple_access_show_recovery_code),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.ContentCopy,
                onClick = onShowRecoveryCode,
            )
        }
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_action_restore_access),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Key,
            onClick = onRestoreAccess,
        )
    }
}

@Composable
private fun SimpleFamilyAccessCard(
    snapshot: ProvisioningSnapshot,
    onOpenFamily: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
    ) {
        Text(
            text = stringResource(R.string.simple_family_access_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_family_access_button),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Groups,
            onClick = onOpenFamily,
        )
        val counterText = if (snapshot.familyMemberSlots > 0) {
            stringResource(
                R.string.simple_family_access_counter,
                snapshot.familyMembersUsed,
                snapshot.familyMemberSlots,
            )
        } else {
            stringResource(R.string.simple_family_access_counter_loading)
        }
        Text(
            text = counterText,
            style = MaterialTheme.typography.bodyMedium,
            color = SimplePremiumDefaults.TextMuted,
        )
    }
}

@Composable
private fun SimpleCommunityCard(
    onOpenChannel: () -> Unit,
    onOpenBot: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
    ) {
        Text(
            text = stringResource(R.string.simple_community_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_community_channel),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            onClick = onOpenChannel,
        )
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_community_bot),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            onClick = onOpenBot,
        )
    }
}

@Composable
private fun SimpleSupportCard(
    onOpenSupport: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
    ) {
        Text(
            text = stringResource(R.string.simple_support_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.simple_premium_support_caption),
            style = MaterialTheme.typography.bodyMedium,
            color = SimplePremiumDefaults.TextMuted,
        )
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_support_send_report),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Favorite,
            onClick = onOpenSupport,
        )
    }
}

private fun openTelegramLink(
    context: android.content.Context,
    link: String,
) {
    val webUri = Uri.parse(link)
    val botHandle = webUri.lastPathSegment
        ?.substringBefore('?')
        ?.trim('/')
        .orEmpty()
    val startPayload = webUri.getQueryParameter("start")
    val telegramUri = if (botHandle.isNotBlank()) {
        Uri.parse(
            buildString {
                append("tg://resolve?domain=")
                append(botHandle)
                if (!startPayload.isNullOrBlank()) {
                    append("&start=")
                    append(Uri.encode(startPayload))
                }
            },
        )
    } else {
        null
    }
    openTelegramIntent(
        context = context,
        telegramUri = telegramUri,
        webUri = webUri,
    )
}

private fun openTelegramIntent(
    context: android.content.Context,
    telegramUri: Uri?,
    webUri: Uri,
) {
    val knownTelegramPackages = listOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
    )
    val openedDirectly = telegramUri != null && knownTelegramPackages.any { packageName ->
        val isInstalled = runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
        if (!isInstalled) {
            return@any false
        }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, telegramUri).apply {
                    setPackage(packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
            true
        }.getOrDefault(false)
    }
    if (openedDirectly) {
        return
    }
    val openedWithGenericIntent = telegramUri != null && runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, telegramUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        true
    }.getOrDefault(false)
    if (!openedWithGenericIntent) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }
}

private fun formatProvisioningStatusText(
    snapshot: ProvisioningSnapshot,
    dateFormatter: DateFormat,
    restoreOnlyVariant: Boolean,
    anonymousResId: Int,
    context: android.content.Context,
): String {
    val presentation = resolveProvisioningStatusPresentation(
        snapshot = snapshot,
        restoreOnlyVariant = restoreOnlyVariant,
    )
    return when (presentation.copy) {
        ProvisioningStatusCopy.TrialUntil ->
            context.getString(R.string.simple_trial_until, dateFormatter.format(Date(presentation.untilMillis!!)))

        ProvisioningStatusCopy.TrialActive ->
            context.getString(R.string.simple_trial_active)

        ProvisioningStatusCopy.PaidUntil ->
            context.getString(R.string.simple_paid_until, dateFormatter.format(Date(presentation.untilMillis!!)))

        ProvisioningStatusCopy.PaidActive ->
            context.getString(R.string.simple_paid_active)

        ProvisioningStatusCopy.PaymentRequired ->
            context.getString(R.string.simple_subscription_payment_required)

        ProvisioningStatusCopy.Expired ->
            context.getString(R.string.simple_subscription_expired)

        ProvisioningStatusCopy.Anonymous ->
            context.getString(anonymousResId)

        ProvisioningStatusCopy.Provisioning ->
            context.getString(R.string.simple_access_creating)

        ProvisioningStatusCopy.Restoring ->
            context.getString(R.string.simple_access_restoring)

        ProvisioningStatusCopy.Error ->
            ProvisioningRepository.userFacingErrorMessage(
                snapshot.lastError,
                ProvisioningRepository.ErrorContext.Refresh,
            )

        ProvisioningStatusCopy.RestoreOnlyUntil ->
            context.getString(R.string.restore_only_access_until, dateFormatter.format(Date(presentation.untilMillis!!)))

        ProvisioningStatusCopy.RestoreOnlyActive ->
            context.getString(R.string.restore_only_access_active)

        ProvisioningStatusCopy.RestoreOnlyExpired ->
            context.getString(R.string.restore_only_access_expired)

        ProvisioningStatusCopy.RestoreOnlyWaitingForCode ->
            context.getString(R.string.restore_only_access_waiting_for_code)
    }
}
