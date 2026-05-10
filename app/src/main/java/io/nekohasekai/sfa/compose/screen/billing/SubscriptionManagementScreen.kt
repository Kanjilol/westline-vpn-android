package io.nekohasekai.sfa.compose.screen.billing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.base.BaseViewModel
import io.nekohasekai.sfa.compose.base.SelectableMessageDialog
import io.nekohasekai.sfa.compose.base.UiEvent
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.RecurringSubscriptionStatus
import io.nekohasekai.sfa.provisioning.SubscriptionManagementResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

data class SubscriptionManagementUiState(
    val isLoading: Boolean = false,
    val isDisablingAutoRenew: Boolean = false,
    val subscription: SubscriptionManagementResponse? = null,
    val errorMessage: String? = null,
)

class SubscriptionManagementViewModel : BaseViewModel<SubscriptionManagementUiState, UiEvent>() {
    override fun createInitialState(): SubscriptionManagementUiState = SubscriptionManagementUiState()

    fun load() {
        if (currentState.isLoading) return
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                updateState { copy(isLoading = true, errorMessage = null) }
            }
            runCatching { ProvisioningRepository.subscriptionManagement() }
                .onSuccess { response ->
                    withContext(Dispatchers.Main) {
                        updateState { copy(isLoading = false, subscription = response) }
                    }
                }
                .onFailure { error ->
                    withContext(Dispatchers.Main) {
                        updateState {
                            copy(
                                isLoading = false,
                                errorMessage = ProvisioningRepository.userFacingErrorMessage(
                                    error,
                                    ProvisioningRepository.ErrorContext.SubscriptionManagement,
                                ),
                            )
                        }
                    }
                }
        }
    }

    fun disableAutoRenew() {
        if (currentState.isDisablingAutoRenew) return
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                updateState { copy(isDisablingAutoRenew = true, errorMessage = null) }
            }
            runCatching { ProvisioningRepository.disableAutoRenew() }
                .onSuccess { response ->
                    withContext(Dispatchers.Main) {
                        updateState { copy(isDisablingAutoRenew = false, subscription = response) }
                    }
                }
                .onFailure { error ->
                    withContext(Dispatchers.Main) {
                        updateState {
                            copy(
                                isDisablingAutoRenew = false,
                                errorMessage = ProvisioningRepository.userFacingErrorMessage(
                                    error,
                                    ProvisioningRepository.ErrorContext.Checkout,
                                ),
                            )
                        }
                    }
                }
        }
    }

    fun clearError() {
        updateState { copy(errorMessage = null) }
    }
}

@Composable
fun SubscriptionManagementRoute(
    onBack: () -> Unit,
    onOpenBilling: () -> Unit,
    viewModel: SubscriptionManagementViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.load()
    }
    SubscriptionManagementScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenBilling = onOpenBilling,
        onDisableAutoRenew = viewModel::disableAutoRenew,
        onDismissError = viewModel::clearError,
    )
}

@Composable
private fun SubscriptionManagementScreen(
    uiState: SubscriptionManagementUiState,
    onBack: () -> Unit,
    onOpenBilling: () -> Unit,
    onDisableAutoRenew: () -> Unit,
    onDismissError: () -> Unit,
) {
    val dateFormatter = DateFormat.getDateInstance(DateFormat.MEDIUM)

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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SimpleGlassIconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.content_description_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SimpleSectionEyebrow(text = stringResource(R.string.simple_subscription_management_caption))
                            Text(
                                text = stringResource(R.string.simple_subscription_management_title),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (uiState.isLoading && uiState.subscription == null) {
                    item {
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
                                text = stringResource(R.string.simple_subscription_management_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SimplePremiumDefaults.TextMuted,
                            )
                        }
                    }
                }

                uiState.subscription?.let { subscription ->
                    item {
                        SimpleGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(30.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.simple_subscription_management_status_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                            SimpleStatusPill(
                                text = subscriptionStatusText(subscription, dateFormatter),
                                active = true,
                            )
                            SimplePremiumPrimaryButton(
                                text = stringResource(R.string.simple_subscription_management_pay),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = subscription.canPay,
                                onClick = onOpenBilling,
                            )
                        }
                    }

                    if (AutoRenewFeatureEnabled) {
                        item {
                            val autoRenew = subscription.autoRenew
                            SimpleGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(30.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.simple_auto_renew_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (autoRenew == null) {
                                    Text(
                                        text = stringResource(R.string.simple_auto_renew_off),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SimplePremiumDefaults.TextMuted,
                                    )
                                } else {
                                    SimpleStatusPill(
                                        text = autoRenewStatusText(autoRenew.status),
                                        active = autoRenew.status == RecurringSubscriptionStatus.ACTIVE ||
                                            autoRenew.status == RecurringSubscriptionStatus.PENDING_ACTIVATION,
                                    )
                                    SubscriptionInfoRow(
                                        icon = Icons.Outlined.CreditCard,
                                        title = stringResource(R.string.simple_auto_renew_email),
                                        value = autoRenew.customerEmail,
                                    )
                                    autoRenew.nextChargeAt?.let { nextChargeAt ->
                                        SubscriptionInfoRow(
                                            icon = Icons.Outlined.Event,
                                            title = stringResource(R.string.simple_auto_renew_next_charge),
                                            value = stringResource(
                                                R.string.simple_auto_renew_next_charge_value,
                                                dateFormatter.format(Date(nextChargeAt)),
                                                autoRenew.nextAmountRub ?: subscription.priceRub,
                                            ),
                                        )
                                    }
                                    if (autoRenew.status == RecurringSubscriptionStatus.ACTIVE ||
                                        autoRenew.status == RecurringSubscriptionStatus.PENDING_ACTIVATION
                                    ) {
                                        SimpleGlassActionButton(
                                            text = if (uiState.isDisablingAutoRenew) {
                                                stringResource(R.string.simple_auto_renew_disabling)
                                            } else {
                                                stringResource(R.string.simple_auto_renew_disable)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            icon = Icons.Outlined.Autorenew,
                                            enabled = !uiState.isDisablingAutoRenew,
                                            onClick = onDisableAutoRenew,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SimplePremiumDefaults.TextMuted,
            modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = SimplePremiumDefaults.TextMuted,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun subscriptionStatusText(
    subscription: SubscriptionManagementResponse,
    dateFormatter: DateFormat,
): String =
    subscription.paidUntil?.let { paidUntil ->
        "Доступ активен до ${dateFormatter.format(Date(paidUntil))}"
    } ?: when (subscription.subscriptionStatus) {
        io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus.TRIALING -> "Пробный доступ активен"
        io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus.ACTIVE -> "Доступ активен"
        io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus.EXPIRED -> "Доступ закончился"
        io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus.PAYMENT_REQUIRED -> "Нужна оплата"
    }

private fun autoRenewStatusText(status: RecurringSubscriptionStatus): String =
    when (status) {
        RecurringSubscriptionStatus.PENDING_ACTIVATION -> "Включится после оплаты"
        RecurringSubscriptionStatus.ACTIVE -> "Автопродление включено"
        RecurringSubscriptionStatus.DISABLED -> "Автопродление отключено"
        RecurringSubscriptionStatus.FAILED -> "Автопродление остановлено"
    }
