package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.PromoCodeDialog
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimpleHeroLabel
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.provisioning.ProvisioningState
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.resolveProvisioningStatusPresentation
import io.nekohasekai.sfa.provisioning.ProvisioningStatusCopy
import java.text.DateFormat
import java.util.Date

@Composable
fun SimpleDashboardScreen(
    serviceStatus: Status,
    uiState: DashboardUiState,
    onPrimaryAction: () -> Unit,
    onProfileSelected: (Long) -> Unit,
    onOpenApps: () -> Unit,
    onOpenLocations: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDeleteCurrentProfile: () -> Unit,
    onReferralPromoChanged: (String) -> Unit = {},
    onApplyReferralPromo: () -> Unit = {},
    onSkipReferralPromo: () -> Unit = {},
    onDismissReferralPromo: () -> Unit = {},
) {
    SimplePremiumTheme {
        OverrideTopBar {}

        if (uiState.showReferralPromoDialog) {
            PromoCodeDialog(
                code = uiState.referralPromoCodeInput,
                onCodeChanged = onReferralPromoChanged,
                onApply = onApplyReferralPromo,
                onSkip = onSkipReferralPromo,
                onDismiss = onDismissReferralPromo,
                errorMessage = uiState.referralPromoErrorMessage,
                isLoading = uiState.referralPromoInProgress,
            )
        }

        val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
        val selectedAppsCount = uiState.simpleAppsRouteState.selectedAppsCount
        val accessLine = formatDashboardProvisioningText(
            snapshot = ProvisioningSnapshot(
                state = uiState.provisioningState,
                subscriptionStatus = uiState.provisioningStatus,
                trialEndsAt = uiState.provisioningTrialEndsAt,
                paidUntil = uiState.provisioningPaidUntil,
                lastError = uiState.provisioningErrorMessage,
            ),
            dateFormatter = dateFormatter,
        )

        val heroState = resolveSimpleDashboardHeroState(
            serviceStatus = serviceStatus,
            provisioningState = uiState.provisioningState,
        )

        val actionLabel = when (heroState) {
            SimpleDashboardHeroState.Connected, SimpleDashboardHeroState.Disconnecting -> stringResource(R.string.simple_action_disconnect)
            SimpleDashboardHeroState.Connecting -> stringResource(R.string.simple_action_preparing)
            SimpleDashboardHeroState.Blocked -> stringResource(R.string.simple_action_choose_plan)
            SimpleDashboardHeroState.Ready -> if (
                uiState.provisioningState == ProvisioningState.Anonymous || uiState.provisioningState == ProvisioningState.Error
            ) {
                stringResource(R.string.simple_action_start_trial)
            } else {
                stringResource(R.string.simple_action_connect)
            }
        }

        val statusPill = when (heroState) {
            SimpleDashboardHeroState.Connected -> stringResource(R.string.simple_premium_status_connected)
            SimpleDashboardHeroState.Connecting -> stringResource(R.string.simple_premium_status_connecting)
            SimpleDashboardHeroState.Disconnecting -> stringResource(R.string.simple_premium_status_disconnecting)
            SimpleDashboardHeroState.Blocked -> stringResource(R.string.simple_premium_status_payment)
            SimpleDashboardHeroState.Ready -> stringResource(R.string.simple_premium_status_ready)
        }
        val fallbackLocation = stringResource(R.string.simple_premium_location_fallback)

        val locationInfo = if (heroState == SimpleDashboardHeroState.Connected) {
            buildLocationInfo(
                selectedProxyLocation = uiState.selectedProxyLocation,
                selectedProxyDelayMs = uiState.dashboardPingMs,
                selectedProfileName = uiState.selectedProfileName,
                provisioningProfileName = uiState.provisioningProfileName,
                fallbackLocation = fallbackLocation,
            )
        } else {
            null
        }

        val appsSummary = when (uiState.simpleAppsRouteState.routeMode) {
            SimpleAppsRouteMode.AllApps -> stringResource(R.string.simple_apps_all_vpn)
            SimpleAppsRouteMode.OnlySelected ->
                stringResource(R.string.simple_apps_only_selected, selectedAppsCount)

            SimpleAppsRouteMode.BypassSelected -> stringResource(R.string.simple_apps_bypass_selected, selectedAppsCount)
        }

        SimplePremiumScreenBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 22.dp, top = 20.dp, end = 22.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HomeHeader(onOpenSettings = onOpenSettings)
                    SimpleStatusPill(text = statusPill)
                    Text(
                        text = accessLine,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SimplePremiumDefaults.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PremiumHeroButton(
                        state = heroState,
                        actionLabel = actionLabel,
                        onActionClick = onPrimaryAction,
                    )
                    if (locationInfo != null) {
                        val canChooseLocation = uiState.availableLocationCount > 1
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (canChooseLocation) {
                                        Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(onClick = onOpenLocations)
                                            .padding(vertical = 8.dp)
                                    } else {
                                        Modifier
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SimpleSectionEyebrow(text = stringResource(R.string.simple_premium_location_label))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = locationInfo.location,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                locationInfo.pingMs?.let { pingMs ->
                                    Text(
                                        text = " · ${pingMs} мс",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = pingColor(pingMs),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (canChooseLocation) {
                                Text(
                                    text = stringResource(R.string.simple_location_choose_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SimplePremiumDefaults.TextMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                AppsOverviewGlassCard(
                    summary = appsSummary,
                    selectedAppsCount = selectedAppsCount,
                    onOpenApps = onOpenApps,
                )
            }
        }
    }
}

@Composable
private fun formatDashboardProvisioningText(
    snapshot: ProvisioningSnapshot,
    dateFormatter: DateFormat,
): String {
    val presentation = resolveProvisioningStatusPresentation(
        snapshot = snapshot,
        restoreOnlyVariant = false,
    )
    return when (presentation.copy) {
        ProvisioningStatusCopy.TrialUntil ->
            stringResource(R.string.simple_trial_until, dateFormatter.format(Date(presentation.untilMillis!!)))

        ProvisioningStatusCopy.TrialActive ->
            stringResource(R.string.simple_trial_active)

        ProvisioningStatusCopy.PaidUntil ->
            stringResource(R.string.simple_paid_until, dateFormatter.format(Date(presentation.untilMillis!!)))

        ProvisioningStatusCopy.PaidActive ->
            stringResource(R.string.simple_paid_active)

        ProvisioningStatusCopy.PaymentRequired ->
            stringResource(R.string.simple_subscription_payment_required)

        ProvisioningStatusCopy.Expired ->
            stringResource(R.string.simple_subscription_expired)

        ProvisioningStatusCopy.Anonymous ->
            stringResource(R.string.simple_trial_invite)

        ProvisioningStatusCopy.Provisioning ->
            stringResource(R.string.simple_access_creating)

        ProvisioningStatusCopy.Restoring ->
            stringResource(R.string.simple_access_restoring)

        ProvisioningStatusCopy.Error ->
            snapshot.lastError ?: stringResource(R.string.simple_backend_error)

        else -> stringResource(R.string.simple_backend_error)
    }
}

private data class LocationInfo(
    val location: String,
    val pingMs: Int?,
)

private fun buildLocationInfo(
    selectedProxyLocation: String?,
    selectedProxyDelayMs: Int?,
    selectedProfileName: String?,
    provisioningProfileName: String?,
    fallbackLocation: String,
): LocationInfo? {
    val preferred = selectedProxyLocation?.takeIf { it.isNotBlank() }
        ?: selectedProfileName?.takeIf { it.isNotBlank() }
        ?: provisioningProfileName?.takeIf { it.isNotBlank() }
    if (preferred == null) {
        return LocationInfo(
            location = fallbackLocation,
            pingMs = selectedProxyDelayMs,
        )
    }
    val normalizedLocation = when {
        preferred.equals("Westline VPN", ignoreCase = true) -> fallbackLocation
        preferred.equals("proxy", ignoreCase = true) -> fallbackLocation
        else -> preferred
    }
    if (normalizedLocation.isBlank()) {
        return null
    }
    return LocationInfo(
        location = normalizedLocation,
        pingMs = selectedProxyDelayMs,
    )
}

private fun pingColor(delayMs: Int): Color {
    val bestColor = Color(0xFF1F6A45)
    val worstColor = Color(0xFF7A2A2A)
    val progress = ((delayMs - 40f) / 360f).coerceIn(0f, 1f)
    return lerp(bestColor, worstColor, progress)
}

@Composable
private fun HomeHeader(
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.simple_auto_access_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        SimpleGlassIconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.title_settings),
                tint = SimplePremiumDefaults.TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PremiumHeroButton(
    state: SimpleDashboardHeroState,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    val actionEnabled = state != SimpleDashboardHeroState.Connecting && state != SimpleDashboardHeroState.Disconnecting
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (pressed && actionEnabled) 0.975f else 1f,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "premium-hero-press",
    )
    val activationFraction by animateFloatAsState(
        targetValue = when (state) {
            SimpleDashboardHeroState.Connecting, SimpleDashboardHeroState.Connected -> 1f
            SimpleDashboardHeroState.Disconnecting -> 0f
            SimpleDashboardHeroState.Ready, SimpleDashboardHeroState.Blocked -> 0f
        },
        animationSpec = tween(
            durationMillis = when (state) {
                SimpleDashboardHeroState.Connecting -> 700
                SimpleDashboardHeroState.Disconnecting -> 420
                else -> 280
            },
            easing = FastOutSlowInEasing,
        ),
        label = "premium-hero-activation",
    )
    val activeColor = SimplePremiumDefaults.Emerald
    val contentColor by animateColorAsState(
        targetValue = when (state) {
            SimpleDashboardHeroState.Blocked -> Color(0xFFFFD48C)
            else -> if (activationFraction > 0.05f) activeColor else MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "premium-hero-content",
    )
    val ringAlpha by animateFloatAsState(
        targetValue = when (state) {
            SimpleDashboardHeroState.Connected -> 1f
            SimpleDashboardHeroState.Connecting -> 0.92f
            SimpleDashboardHeroState.Disconnecting -> activationFraction
            SimpleDashboardHeroState.Ready, SimpleDashboardHeroState.Blocked -> 0f
        },
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "premium-ring-alpha",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "premium-hero")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "premium-hero-pulse-scale",
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "premium-hero-pulse-alpha",
    )
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "premium-hero-rotation",
    )
    val ringSweep by infiniteTransition.animateFloat(
        initialValue = 92f,
        targetValue = 286f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "premium-hero-sweep",
    )
    val glowAlpha = when (state) {
        SimpleDashboardHeroState.Connected, SimpleDashboardHeroState.Connecting ->
            (0.18f + (0.12f * pulseAlpha)) * ringAlpha

        SimpleDashboardHeroState.Disconnecting -> 0.14f * activationFraction
        SimpleDashboardHeroState.Ready, SimpleDashboardHeroState.Blocked -> 0f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(248.dp)
                .alpha(glowAlpha)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SimplePremiumDefaults.Emerald.copy(alpha = 0.34f),
                            SimplePremiumDefaults.Emerald.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Canvas(modifier = Modifier.size(220.dp)) {
            val stroke = 3.6.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            when (state) {
                SimpleDashboardHeroState.Connected -> drawArc(
                    color = SimplePremiumDefaults.Emerald.copy(alpha = ringAlpha),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )

                SimpleDashboardHeroState.Connecting -> drawArc(
                    color = SimplePremiumDefaults.Emerald.copy(alpha = ringAlpha),
                    startAngle = ringRotation - 90f,
                    sweepAngle = ringSweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )

                SimpleDashboardHeroState.Disconnecting -> drawArc(
                    color = SimplePremiumDefaults.Emerald.copy(alpha = ringAlpha),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )

                else -> Unit
            }
        }

        Box(
            modifier = Modifier
                .size(172.dp)
                .graphicsLayer {
                    scaleX = pressedScale
                    scaleY = pressedScale
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.08f),
                            SimplePremiumDefaults.GlassSurfaceRaised,
                            Color(0xFF101520),
                        ),
                    ),
                )
                .clickable(
                    enabled = actionEnabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onActionClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(42.dp),
                )
                if (state == SimpleDashboardHeroState.Connecting || state == SimpleDashboardHeroState.Disconnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.2.dp,
                        color = contentColor,
                        trackColor = Color.White.copy(alpha = 0.08f),
                    )
                } else {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.titleLarge.copy(
                            shadow = if (activationFraction > 0.05f) {
                                Shadow(
                                    color = SimplePremiumDefaults.Emerald.copy(alpha = 0.46f * activationFraction),
                                    offset = androidx.compose.ui.geometry.Offset.Zero,
                                    blurRadius = 18f,
                                )
                            } else {
                                null
                            },
                        ),
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppsOverviewGlassCard(
    summary: String,
    selectedAppsCount: Int,
    onOpenApps: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = stringResource(R.string.title_apps),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (selectedAppsCount > 0) {
                        summary
                    } else {
                        stringResource(R.string.simple_premium_apps_fallback)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SimplePremiumDefaults.TextMuted,
                )
            }
            SimpleGlassIconButton(onClick = onOpenApps) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = stringResource(R.string.simple_choose_apps),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun buildLocationLine(
    selectedProxyLocation: String?,
    selectedProxyDelayMs: Int?,
    selectedProfileName: String?,
    provisioningProfileName: String?,
    fallbackLocation: String,
): String? {
    val preferred = selectedProxyLocation?.takeIf { it.isNotBlank() }
        ?: selectedProfileName?.takeIf { it.isNotBlank() }
        ?: provisioningProfileName?.takeIf { it.isNotBlank() }
    if (preferred == null) {
        return selectedProxyDelayMs?.let { "$fallbackLocation · ${it} мс" } ?: fallbackLocation
    }
    val normalizedLocation = when {
        preferred.equals("Westline VPN", ignoreCase = true) -> fallbackLocation
        preferred.equals("proxy", ignoreCase = true) -> fallbackLocation
        else -> preferred
    }
    if (normalizedLocation.isNullOrBlank()) {
        return null
    }
    return selectedProxyDelayMs?.let { "$normalizedLocation · ${it} мс" } ?: normalizedLocation
}
