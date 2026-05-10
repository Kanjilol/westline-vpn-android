package io.nekohasekai.sfa.compose.screen.profileoverride

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.base.GlobalEventBus
import io.nekohasekai.sfa.compose.base.UiEvent
import io.nekohasekai.sfa.compose.shared.PackageCache
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassTextField
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.vendor.PackageQueryManager
import io.nekohasekai.sfa.vendor.PrivilegedAccessRequiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SimplePerAppProxyScreen(
    serviceStatus: Status,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: SimplePerAppProxyViewModel = viewModel(),
) {
    SimplePremiumTheme {
        OverrideTopBar {}

        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val uiState by viewModel.uiState.collectAsState()
        var applyChangesJob by remember { mutableStateOf<Job?>(null) }

        fun preloadVisibleIcons(packageList: List<PackageCache>) {
            coroutineScope.launch(Dispatchers.Default) {
                packageList.take(24).forEach { it.applicationIcon }
            }
            coroutineScope.launch(Dispatchers.Default) {
                packageList.drop(24).forEach { it.applicationIcon }
            }
        }

        fun scheduleServiceReload() {
            if (serviceStatus != Status.Started && serviceStatus != Status.Starting) return
            applyChangesJob?.cancel()
            applyChangesJob = coroutineScope.launch {
                delay(800)
                GlobalEventBus.emit(UiEvent.RequestApplyServiceChanges)
            }
        }

        LaunchedEffect(Unit) {
            val packageManagerFlags = 0
            val retryFlags = 0

            val loadResult =
                withContext(Dispatchers.IO) {
                    try {
                        val installedPackages = PackageQueryManager.getInstalledPackages(packageManagerFlags, retryFlags)
                        val packageManager = context.packageManager
                        installedPackages.mapNotNull { packageInfo ->
                            if (packageInfo.packageName == context.packageName) return@mapNotNull null
                            val appInfo = packageInfo.applicationInfo ?: return@mapNotNull null
                            PackageCache(packageInfo, appInfo, packageManager)
                        }
                    } catch (_: PrivilegedAccessRequiredException) {
                        null
                    }
                }

            if (loadResult == null) {
                Toast.makeText(
                    context,
                    R.string.privileged_access_required,
                    Toast.LENGTH_LONG,
                ).show()
                viewModel.onPackagesLoadFailed()
                return@LaunchedEffect
            }

            viewModel.onPackagesLoaded(loadResult)
        }

        LaunchedEffect(uiState.displayPackages) {
            preloadVisibleIcons(uiState.displayPackages)
        }

        SimplePremiumScreenBackground {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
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
                                text = stringResource(R.string.title_apps),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.simple_premium_apps_caption),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SimplePremiumDefaults.TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.padding(start = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SimpleGlassIconButton(onClick = onOpenSettings) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.title_settings),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            SimpleGlassIconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.content_description_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                item {
                    SimpleGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(30.dp),
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.simple_app_selection_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.simple_app_selection_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SimpleModePill(
                                modifier = Modifier.weight(1f),
                                selected = uiState.routeMode == SimplePerAppProxyRouteMode.ViaVpn,
                                text = stringResource(R.string.simple_apps_mode_vpn),
                                onClick = {
                                    viewModel.setRouteMode(SimplePerAppProxyRouteMode.ViaVpn)
                                    scheduleServiceReload()
                                },
                            )
                            SimpleModePill(
                                modifier = Modifier.weight(1f),
                                selected = uiState.routeMode == SimplePerAppProxyRouteMode.Direct,
                                text = stringResource(R.string.simple_apps_mode_direct),
                                onClick = {
                                    viewModel.setRouteMode(SimplePerAppProxyRouteMode.Direct)
                                    scheduleServiceReload()
                                },
                            )
                        }
                        Text(
                            text = if (uiState.routeMode == SimplePerAppProxyRouteMode.ViaVpn) {
                                stringResource(R.string.simple_apps_mode_vpn_description)
                            } else {
                                stringResource(R.string.simple_apps_mode_direct_description)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        HorizontalDivider(color = SimplePremiumDefaults.GlassBorderSoft)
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
                                    text = stringResource(R.string.simple_hide_system_apps),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.simple_hide_system_apps_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SimplePremiumDefaults.TextMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = uiState.hideSystemApps,
                                onCheckedChange = {
                                    viewModel.setHideSystemApps(it)
                                },
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .graphicsLayer {
                                        scaleX = 0.88f
                                        scaleY = 0.88f
                                    },
                            )
                        }
                    }
                }

                item {
                    SimpleGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(30.dp),
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        SimpleGlassTextField(
                            value = uiState.searchQuery,
                            onValueChange = {
                                viewModel.setSearchQuery(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.simple_apps_search_hint)) },
                            leading = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = SimplePremiumDefaults.TextMuted,
                                )
                            },
                            enabled = !uiState.isLoading,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (uiState.isLoading) {
                                SimpleStatusPill(
                                    text = stringResource(R.string.simple_apps_loading_list),
                                    modifier = Modifier.weight(1f),
                                    active = false,
                                )
                            } else {
                                SimpleStatusPill(
                                    text = context.getString(
                                        R.string.simple_apps_selected_count,
                                        uiState.selectedPackageNames.size,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    active = uiState.selectedPackageNames.isNotEmpty(),
                                )
                                SimpleStatusPill(
                                    text = context.getString(R.string.simple_apps_total_count, uiState.displayPackages.size),
                                    modifier = Modifier.weight(1f),
                                    active = false,
                                )
                            }
                        }
                        if (uiState.isLoading) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = SimplePremiumDefaults.Emerald,
                                trackColor = SimplePremiumDefaults.GlassSurfaceHighlight,
                            )
                        } else {
                            Text(
                                text = if (uiState.selectedPackageNames.isEmpty()) {
                                    stringResource(R.string.simple_apps_empty_selection_hint)
                                } else {
                                    stringResource(R.string.simple_apps_reconnect_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SimplePremiumDefaults.TextMuted,
                            )
                        }
                    }
                }

                if (!uiState.isLoading) {
                    items(uiState.displayPackages, key = { it.packageName }) { packageCache ->
                        SimpleAppRow(
                            packageCache = packageCache,
                            selected = uiState.selectedPackageNames.contains(packageCache.packageName),
                            onToggle = { checked ->
                                viewModel.setPackageSelected(packageCache.packageName, checked)
                                scheduleServiceReload()
                            },
                            showSystemBadge = packageCache.isHiddenSystemPackage && !uiState.hideSystemApps,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleModePill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    SimpleGlassCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        active = selected,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) SimplePremiumDefaults.Emerald else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SimpleAppRow(
    packageCache: PackageCache,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    showSystemBadge: Boolean,
) {
    SimpleGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!selected) },
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        active = selected,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SimplePremiumDefaults.GlassSurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = packageCache.applicationIcon,
                    contentDescription = stringResource(R.string.content_description_app_icon),
                    modifier = Modifier.size(32.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = packageCache.applicationLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = packageCache.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = SimplePremiumDefaults.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showSystemBadge) {
                    SimpleStatusPill(
                        text = stringResource(R.string.simple_apps_system_badge),
                        active = false,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) SimplePremiumDefaults.EmeraldSoft else SimplePremiumDefaults.GlassSurfaceRaised,
                    )
                    .clickable { onToggle(!selected) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (selected) {
                        stringResource(R.string.simple_apps_selected_chip)
                    } else {
                        stringResource(R.string.simple_apps_select_chip)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) SimplePremiumDefaults.Emerald else SimplePremiumDefaults.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
