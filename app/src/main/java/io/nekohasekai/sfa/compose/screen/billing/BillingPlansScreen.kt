package io.nekohasekai.sfa.compose.screen.billing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.base.SelectableMessageDialog
import io.nekohasekai.sfa.constant.Status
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
import io.nekohasekai.sfa.ktx.launchCustomTab
import io.nekohasekai.sfa.provisioning.BillingPlan
import io.nekohasekai.sfa.provisioning.BillingPlanPromoPreview
import io.nekohasekai.sfa.provisioning.CheckoutProvider
import androidx.compose.foundation.text.ClickableText

@Composable
fun BillingPlansRoute(
    serviceStatus: Status,
    onBack: () -> Unit,
    viewModel: BillingPlansViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(serviceStatus) {
        viewModel.onScreenVisible(serviceStatus)
    }
    BillingPlansScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = { viewModel.retryLoadPlans(serviceStatus) },
        onPlanSelected = viewModel::selectPlan,
        onProviderSelected = viewModel::selectProvider,
        onAutoRenewChanged = viewModel::setAutoRenewEnabled,
        onPayerEmailChanged = viewModel::updatePayerEmail,
        onDiscountPromoCodeChanged = viewModel::updateDiscountPromoCode,
        onApplyDiscountPromoCode = viewModel::applyDiscountPromoCode,
        onContinue = viewModel::startCheckout,
        onDismissError = viewModel::clearError,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingPlansScreen(
    uiState: BillingPlansUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlanSelected: (String) -> Unit,
    onProviderSelected: (String) -> Unit,
    onAutoRenewChanged: (Boolean) -> Unit,
    onPayerEmailChanged: (String) -> Unit,
    onDiscountPromoCodeChanged: (String) -> Unit,
    onApplyDiscountPromoCode: () -> Unit,
    onContinue: () -> Unit,
    onDismissError: () -> Unit,
) {
    val context = LocalContext.current
    val legalBaseUrl = remember { BuildConfig.PROVISIONING_BASE_URL.trimEnd('/').takeIf { it.isNotBlank() } }
    var acceptedLegal by rememberSaveable { mutableStateOf(legalBaseUrl == null) }
    var acceptedAutoRenew by rememberSaveable { mutableStateOf(false) }
    val legalAgreementText = remember(legalBaseUrl) {
        buildAnnotatedString {
            append(context.getString(R.string.simple_paywall_accept_legal_prefix))
            append(" ")
            appendLinkSegment(
                text = context.getString(R.string.simple_paywall_legal_offer_link),
                tag = "offer",
            )
            append(", ")
            appendLinkSegment(
                text = context.getString(R.string.simple_paywall_legal_terms_link),
                tag = "terms",
            )
            append(", ")
            appendLinkSegment(
                text = context.getString(R.string.simple_paywall_legal_privacy_link),
                tag = "privacy",
            )
            append(" и ")
            appendLinkSegment(
                text = context.getString(R.string.simple_paywall_legal_user_agreement_link),
                tag = "user-agreement",
            )
            append(".")
        }
    }

    SimplePremiumTheme {
        OverrideTopBar {}

        uiState.errorMessage?.let { message ->
            SelectableMessageDialog(
                title = stringResource(R.string.error_title),
                message = message,
                onDismiss = onDismissError,
            )
        }

        SimplePremiumScreenBackground {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = SimplePremiumDefaults.Emerald)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SimpleSectionEyebrow(text = stringResource(R.string.simple_premium_paywall_caption))
                                    Text(
                                        text = stringResource(R.string.simple_paywall_title),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                SimpleGlassIconButton(onClick = onBack) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(R.string.content_description_back),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            SimpleStatusPill(
                                text = stringResource(R.string.simple_paywall_headline),
                                active = true,
                            )
                        }
                    }

                    items(uiState.plans.size) { index ->
                        val plan = uiState.plans[index]
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 380,
                                    delayMillis = index * 50,
                                    easing = FastOutSlowInEasing,
                                ),
                            ) + slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 420,
                                    delayMillis = index * 50,
                                    easing = FastOutSlowInEasing,
                                ),
                                initialOffsetY = { it / 6 },
                            ),
                        ) {
                            BillingPlanCard(
                                plan = plan,
                                promoPreview = uiState.promoPreviewFor(plan.planId),
                                selected = plan.planId == uiState.selectedPlanId,
                                onClick = { onPlanSelected(plan.planId) },
                            )
                        }
                    }

                    item {
                        if (uiState.plans.isEmpty()) {
                            SimpleGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(30.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.simple_paywall_unavailable_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.simple_paywall_unavailable_description),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SimplePremiumDefaults.TextMuted,
                                )
                                SimpleGlassActionButton(
                                    text = stringResource(R.string.update),
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onRetry,
                                )
                            }
                        }
                    }

                    if (uiState.visibleProviders.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.simple_paywall_provider_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                uiState.visibleProviders.forEach { provider ->
                                    BillingProviderCard(
                                        provider = provider,
                                        selected = provider.provider == uiState.selectedProviderId,
                                        onClick = { onProviderSelected(provider.provider) },
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.canShowAutoRenew) {
                        item {
                            BillingAutoRenewCard(
                                checked = uiState.autoRenewEnabled,
                                acceptedAutoRenew = acceptedAutoRenew,
                                onCheckedChange = {
                                    onAutoRenewChanged(it)
                                    if (!it) {
                                        acceptedAutoRenew = false
                                    }
                                },
                                onAcceptedAutoRenewChange = { acceptedAutoRenew = it },
                            )
                        }
                    }

                    if (uiState.selectedProviderRequiresEmail) {
                        item {
                            BillingEmailCard(
                                payerEmail = uiState.payerEmail,
                                payerEmailError = uiState.payerEmailError,
                                onPayerEmailChanged = onPayerEmailChanged,
                            )
                        }
                    }

                    if (uiState.canUseDiscountPromoCode) {
                        item {
                            BillingPromoCard(
                                discountPromoCode = uiState.discountPromoCode,
                                discountPercent = uiState.promoPreviewDiscountPercent,
                                error = uiState.discountPromoError,
                                isApplying = uiState.isApplyingPromoCode,
                                onDiscountPromoCodeChanged = onDiscountPromoCodeChanged,
                                onApplyDiscountPromoCode = onApplyDiscountPromoCode,
                            )
                        }
                    }

                    item {
                        BillingLegalAndSummaryCard(
                            legalBaseUrl = legalBaseUrl,
                            acceptedLegal = acceptedLegal,
                            onAcceptedLegalChange = { acceptedLegal = it },
                            legalAgreementText = legalAgreementText,
                            selectedPlan = uiState.selectedPlan,
                            selectedPlanPreview = uiState.selectedPlanId?.let { uiState.promoPreviewFor(it) },
                            isCheckingOut = uiState.isCheckingOut,
                            paymentEnabled = !uiState.isLoading &&
                                !uiState.isCheckingOut &&
                                !uiState.isApplyingPromoCode &&
                                uiState.selectedPlan != null &&
                                (!uiState.selectedProviderRequiresEmail || uiState.payerEmail.isNotBlank()) &&
                                (!uiState.effectiveAutoRenewEnabled || acceptedAutoRenew) &&
                                acceptedLegal,
                            onContinue = onContinue,
                            context = context,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BillingAutoRenewCard(
    checked: Boolean,
    acceptedAutoRenew: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onAcceptedAutoRenewChange: (Boolean) -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.simple_auto_renew_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.simple_auto_renew_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SimplePremiumDefaults.TextMuted,
                    )
                }
            }
            if (checked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(
                        checked = acceptedAutoRenew,
                        onCheckedChange = onAcceptedAutoRenewChange,
                    )
                    Text(
                        text = stringResource(R.string.simple_auto_renew_consent),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SimplePremiumDefaults.TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun BillingEmailCard(
    payerEmail: String,
    payerEmailError: String?,
    onPayerEmailChanged: (String) -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.simple_paywall_email_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            SimpleGlassTextField(
                value = payerEmail,
                onValueChange = onPayerEmailChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.simple_paywall_email_label)) },
                placeholder = { Text(stringResource(R.string.simple_paywall_email_placeholder)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
            )
            if (!payerEmailError.isNullOrBlank()) {
                Text(
                    text = payerEmailError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(R.string.simple_paywall_return_hint),
                style = MaterialTheme.typography.bodySmall,
                color = SimplePremiumDefaults.TextSoft,
            )
        }
    }
}

@Composable
private fun BillingPromoCard(
    discountPromoCode: String,
    discountPercent: Int?,
    error: String?,
    isApplying: Boolean,
    onDiscountPromoCodeChanged: (String) -> Unit,
    onApplyDiscountPromoCode: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.promo_payment_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.promo_payment_description),
                style = MaterialTheme.typography.bodyMedium,
                color = SimplePremiumDefaults.TextMuted,
            )
            SimpleGlassTextField(
                value = discountPromoCode,
                onValueChange = onDiscountPromoCodeChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.promo_code_label)) },
                placeholder = { Text(stringResource(R.string.promo_code_placeholder)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
            )
            SimpleGlassActionButton(
                text = stringResource(R.string.promo_apply),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isApplying && discountPromoCode.isNotBlank(),
                onClick = onApplyDiscountPromoCode,
            )
            discountPercent?.let { percent ->
                Text(
                    text = stringResource(R.string.promo_applied_percent, percent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SimplePremiumDefaults.Emerald,
                )
            }
            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun BillingLegalAndSummaryCard(
    legalBaseUrl: String?,
    acceptedLegal: Boolean,
    onAcceptedLegalChange: (Boolean) -> Unit,
    legalAgreementText: androidx.compose.ui.text.AnnotatedString,
    selectedPlan: BillingPlan?,
    selectedPlanPreview: BillingPlanPromoPreview?,
    isCheckingOut: Boolean,
    paymentEnabled: Boolean,
    onContinue: () -> Unit,
    context: android.content.Context,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            legalBaseUrl?.let { baseUrl ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(
                        checked = acceptedLegal,
                        onCheckedChange = onAcceptedLegalChange,
                    )
                    ClickableText(
                        text = legalAgreementText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = SimplePremiumDefaults.TextMuted,
                        ),
                        modifier = Modifier.weight(1f),
                        onClick = { offset ->
                            legalAgreementText
                                .getStringAnnotations(start = offset, end = offset)
                                .firstOrNull()
                                ?.let { annotation ->
                                    context.launchCustomTab("$baseUrl/${annotation.tag}.pdf")
                                }
                        },
                    )
                }
            }
            selectedPlan?.let { plan ->
                val finalPrice = selectedPlanPreview?.finalPriceRub ?: plan.priceRub
                Text(
                    text = stringResource(
                        R.string.simple_paywall_footer,
                        plan.title,
                        finalPrice,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SimplePremiumDefaults.TextMuted,
                )
            }
            if (isCheckingOut) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = SimplePremiumDefaults.Emerald,
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.simple_paywall_opening_payment_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = SimplePremiumDefaults.TextMuted,
                    )
                }
            }
            SimplePremiumPrimaryButton(
                text = stringResource(
                    if (isCheckingOut) {
                        R.string.simple_paywall_opening_payment
                    } else {
                        R.string.simple_paywall_continue
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
                enabled = paymentEnabled,
                onClick = onContinue,
            )
        }
    }
}

@Composable
private fun BillingProviderCard(
    provider: CheckoutProvider,
    selected: Boolean,
    onClick: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) SimplePremiumDefaults.Emerald.copy(alpha = 0.72f) else SimplePremiumDefaults.GlassBorder,
                shape = RoundedCornerShape(24.dp),
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
        active = selected,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = provider.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = when (provider.provider) {
                    "freekassa_card" -> Icons.Outlined.CreditCard
                    "freekassa_sbp" -> Icons.Outlined.QrCode2
                    else -> Icons.AutoMirrored.Outlined.OpenInNew
                },
                contentDescription = null,
                tint = if (selected) SimplePremiumDefaults.Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendLinkSegment(
    text: String,
    tag: String,
) {
    pushStringAnnotation(tag = tag, annotation = tag)
    pushStyle(
        SpanStyle(
            color = SimplePremiumDefaults.Emerald,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium,
        ),
    )
    append(text)
    pop()
    pop()
}

@Composable
private fun BillingPlanCard(
    plan: BillingPlan,
    promoPreview: BillingPlanPromoPreview?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "billing-plan")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = if (selected) 0.12f else 0f,
        targetValue = if (selected) 0.26f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "billing-plan-glow",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.985f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "billing-plan-scale",
    )

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .alpha(glowAlpha)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SimplePremiumDefaults.Emerald.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        SimpleGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (selected) 1f else 0.9f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        SimplePremiumDefaults.Emerald.copy(alpha = 0.72f)
                    } else {
                        SimplePremiumDefaults.GlassBorder
                    },
                    shape = RoundedCornerShape(32.dp),
                )
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(32.dp),
            contentPadding = PaddingValues(20.dp),
            active = selected,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(
                            R.string.simple_paywall_monthly_price,
                            promoPreview?.finalMonthlyEquivalentRub ?: plan.monthlyEquivalentRub,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SimplePremiumDefaults.TextMuted,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!plan.badgeText.isNullOrBlank()) {
                        SimpleStatusPill(
                            text = plan.badgeText,
                            active = plan.isRecommended,
                        )
                    }
                }
            }
            Text(
                text = stringResource(
                    R.string.simple_paywall_plan_summary,
                    plan.months,
                    promoPreview?.finalPriceRub ?: plan.priceRub,
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            if (promoPreview != null) {
                Text(
                    text = stringResource(R.string.simple_paywall_old_price, promoPreview.originalPriceRub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SimplePremiumDefaults.TextSoft,
                    textDecoration = TextDecoration.LineThrough,
                )
                Text(
                    text = stringResource(R.string.promo_discount_amount, promoPreview.discountAmountRub),
                    style = MaterialTheme.typography.bodySmall,
                    color = SimplePremiumDefaults.Emerald,
                )
            }
        }
    }
}
