package io.nekohasekai.sfa.compose.screen.billing

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.viewModelScope
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.base.BaseViewModel
import io.nekohasekai.sfa.compose.base.UiEvent
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.provisioning.BillingPlan
import io.nekohasekai.sfa.provisioning.BillingPlanPromoPreview
import io.nekohasekai.sfa.provisioning.CheckoutProvider
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Temporary kill switch: FreeKassa recurrent payments are unavailable for the live shop.
internal const val AutoRenewFeatureEnabled = false

data class BillingPlansUiState(
    val isLoading: Boolean = false,
    val isCheckingOut: Boolean = false,
    val plans: List<BillingPlan> = emptyList(),
    val providers: List<CheckoutProvider> = emptyList(),
    val selectedPlanId: String? = null,
    val selectedProviderId: String? = null,
    val autoRenewEnabled: Boolean = false,
    val payerEmail: String = "",
    val payerEmailError: String? = null,
    val canUseDiscountPromoCode: Boolean = false,
    val discountPromoCode: String = "",
    val appliedDiscountPromoCode: String = "",
    val promoPreviewByPlanId: Map<String, BillingPlanPromoPreview> = emptyMap(),
    val promoPreviewDiscountPercent: Int? = null,
    val isApplyingPromoCode: Boolean = false,
    val discountPromoError: String? = null,
    val errorMessage: String? = null,
) {
    val selectedPlan: BillingPlan?
        get() = plans.firstOrNull { it.planId == selectedPlanId }

    val selectedProvider: CheckoutProvider?
        get() = providers.firstOrNull { it.provider == selectedProviderId }

    val selectedProviderRequiresEmail: Boolean
        get() = BillingEmailValidator.requiresPayerEmail(selectedProviderId, effectiveAutoRenewEnabled)

    val canShowAutoRenew: Boolean
        get() = AutoRenewFeatureEnabled &&
            selectedProviderId != BillingEmailValidator.sbpProvider &&
            providers.any { it.provider == BillingEmailValidator.cardProvider }

    val visibleProviders: List<CheckoutProvider>
        get() = if (effectiveAutoRenewEnabled) {
            providers.filter { it.provider == BillingEmailValidator.cardProvider }
        } else {
            providers
        }

    val effectiveAutoRenewEnabled: Boolean
        get() = AutoRenewFeatureEnabled && autoRenewEnabled

    fun promoPreviewFor(planId: String): BillingPlanPromoPreview? =
        promoPreviewByPlanId[planId]
}

class BillingPlansViewModel : BaseViewModel<BillingPlansUiState, UiEvent>() {
    private companion object {
        const val TAG = "WestlineBilling"
    }

    private var hasLoadedPlans: Boolean = false

    override fun createInitialState(): BillingPlansUiState = BillingPlansUiState(
        payerEmail = Settings.provisioningBillingEmail,
        discountPromoCode = ProvisioningRepository.pendingDiscountPromoCode(),
    )

    fun onScreenVisible(serviceStatus: Status) {
        if (currentState.errorMessage == null && (currentState.plans.isEmpty() || !hasLoadedPlans)) {
            loadPlans(force = true)
        } else {
            updateState { copy(isLoading = false) }
        }
    }

    fun loadPlans(force: Boolean = false) {
        if (currentState.isLoading && !force) {
            return
        }
        if (!force && hasLoadedPlans && currentState.plans.isNotEmpty()) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                updateState { copy(isLoading = true, errorMessage = null) }
            }
            runCatching {
                ProvisioningRepository.billingPlans()
            }.onSuccess { response ->
                val sortedPlans = response.plans.sortedWith(
                    compareBy<BillingPlan> { it.sortOrder }.thenBy { it.months },
                )
                val filteredProviders = BillingEmailValidator.freeKassaProviders.mapNotNull { providerId ->
                    response.providers.firstOrNull { it.provider == providerId }
                }
                val candidatePromoCode = if (response.canUseDiscountPromoCode) {
                    currentState.discountPromoCode.ifBlank { ProvisioningRepository.pendingDiscountPromoCode() }
                } else {
                    ""
                }
                val previewResult = candidatePromoCode
                    .takeIf { it.isNotBlank() }
                    ?.let { code -> runCatching { ProvisioningRepository.previewDiscountPromoCode(code) } }
                val preview = previewResult?.getOrNull()
                val previewError = previewResult?.exceptionOrNull()?.let { error ->
                    ProvisioningRepository.userFacingErrorMessage(
                        error,
                        ProvisioningRepository.ErrorContext.Checkout,
                    )
                }
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isLoading = false,
                            plans = sortedPlans,
                            providers = filteredProviders,
                            payerEmailError = null,
                            canUseDiscountPromoCode = response.canUseDiscountPromoCode,
                            discountPromoCode = if (response.canUseDiscountPromoCode) {
                                preview?.discountPromoCode ?: candidatePromoCode
                            } else {
                                ""
                            },
                            appliedDiscountPromoCode = preview?.discountPromoCode.orEmpty(),
                            promoPreviewByPlanId = preview?.plans?.associateBy { it.planId }.orEmpty(),
                            promoPreviewDiscountPercent = preview?.discountPercent,
                            discountPromoError = previewError,
                            errorMessage = null,
                            selectedPlanId = selectedPlanId
                                ?: sortedPlans.firstOrNull { it.isRecommended }?.planId
                                ?: sortedPlans.firstOrNull()?.planId,
                            selectedProviderId = selectedProviderId
                                ?: filteredProviders.firstOrNull { it.recommended }?.provider
                                ?: filteredProviders.firstOrNull()?.provider,
                        )
                    }
                    hasLoadedPlans = sortedPlans.isNotEmpty()
                }
            }.onFailure { error ->
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isLoading = false,
                            errorMessage = ProvisioningRepository.userFacingErrorMessage(
                                error,
                                ProvisioningRepository.ErrorContext.BillingPlans,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun selectPlan(planId: String) {
        updateState { copy(selectedPlanId = planId) }
    }

    fun selectProvider(providerId: String) {
        updateState {
            copy(
                selectedProviderId = providerId,
                autoRenewEnabled = effectiveAutoRenewEnabled && providerId == BillingEmailValidator.cardProvider,
                payerEmailError = null,
                errorMessage = null,
            )
        }
    }

    fun setAutoRenewEnabled(enabled: Boolean) {
        if (!AutoRenewFeatureEnabled) {
            updateState { copy(autoRenewEnabled = false, payerEmailError = null, errorMessage = null) }
            return
        }
        updateState {
            val cardProviderId = providers.firstOrNull { it.provider == BillingEmailValidator.cardProvider }?.provider
            copy(
                autoRenewEnabled = enabled && cardProviderId != null,
                selectedProviderId = if (enabled && cardProviderId != null) {
                    cardProviderId
                } else {
                    selectedProviderId
                },
                payerEmailError = null,
                errorMessage = null,
            )
        }
    }

    fun updatePayerEmail(email: String) {
        updateState { copy(payerEmail = email, payerEmailError = null) }
    }

    fun updateDiscountPromoCode(code: String) {
        updateState {
            val changedAppliedCode = appliedDiscountPromoCode.isNotBlank() && code != appliedDiscountPromoCode
            copy(
                discountPromoCode = code,
                appliedDiscountPromoCode = if (changedAppliedCode) "" else appliedDiscountPromoCode,
                promoPreviewByPlanId = if (changedAppliedCode) emptyMap() else promoPreviewByPlanId,
                promoPreviewDiscountPercent = if (changedAppliedCode) null else promoPreviewDiscountPercent,
                discountPromoError = null,
                errorMessage = null,
            )
        }
    }

    fun clearError() {
        updateState { copy(errorMessage = null) }
    }

    fun retryLoadPlans(serviceStatus: Status) {
        loadPlans(force = true)
    }

    fun applyDiscountPromoCode() {
        if (!currentState.canUseDiscountPromoCode) {
            return
        }
        val code = currentState.discountPromoCode.trim()
        if (code.isBlank()) {
            updateState {
                copy(discountPromoError = Application.application.getString(R.string.promo_code_required))
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                updateState { copy(isApplyingPromoCode = true, discountPromoError = null, errorMessage = null) }
            }
            runCatching {
                ProvisioningRepository.previewDiscountPromoCode(code)
            }.onSuccess { preview ->
                ProvisioningRepository.rememberPendingDiscountPromoCode(preview.discountPromoCode)
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isApplyingPromoCode = false,
                            discountPromoCode = preview.discountPromoCode,
                            appliedDiscountPromoCode = preview.discountPromoCode,
                            promoPreviewByPlanId = preview.plans.associateBy { it.planId },
                            promoPreviewDiscountPercent = preview.discountPercent,
                            discountPromoError = null,
                        )
                    }
                }
            }.onFailure { error ->
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isApplyingPromoCode = false,
                            appliedDiscountPromoCode = "",
                            promoPreviewByPlanId = emptyMap(),
                            promoPreviewDiscountPercent = null,
                            discountPromoError = ProvisioningRepository.userFacingErrorMessage(
                                error,
                                ProvisioningRepository.ErrorContext.Checkout,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun startCheckout() {
        val selectedPlan = currentState.selectedPlan ?: return
        val selectedProvider = currentState.selectedProvider?.provider
        val payerEmailForCheckout = BillingEmailValidator.checkoutPayerEmail(
            providerId = selectedProvider,
            email = currentState.payerEmail,
            autoRenewEnabled = currentState.effectiveAutoRenewEnabled,
        )
        if (BillingEmailValidator.requiresPayerEmail(selectedProvider, currentState.effectiveAutoRenewEnabled)) {
            val emailError = BillingEmailValidator.validationError(currentState.payerEmail.trim())
            if (emailError != null) {
                updateState { copy(payerEmailError = emailError) }
                return
            }
        }
        if (
            currentState.canUseDiscountPromoCode &&
            currentState.discountPromoCode.isNotBlank() &&
            currentState.appliedDiscountPromoCode.isBlank()
        ) {
            updateState {
                copy(discountPromoError = Application.application.getString(R.string.promo_apply_before_checkout))
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                updateState { copy(isCheckingOut = true, errorMessage = null, payerEmailError = null) }
            }
            val startedAt = SystemClock.elapsedRealtime()
            runCatching {
                ProvisioningRepository.createCheckoutUrl(
                    planId = selectedPlan.planId,
                    provider = selectedProvider,
                    payerEmail = payerEmailForCheckout,
                    discountPromoCode = currentState.appliedDiscountPromoCode
                        .takeIf { currentState.canUseDiscountPromoCode }
                        ?.takeIf { it.isNotBlank() },
                    autoRenew = currentState.effectiveAutoRenewEnabled,
                )
            }.onSuccess { paymentUrl ->
                Log.i(
                    TAG,
                    "Checkout URL created in ${SystemClock.elapsedRealtime() - startedAt}ms " +
                        "provider=${selectedProvider ?: "default"} plan=${selectedPlan.planId}",
                )
                if (!payerEmailForCheckout.isNullOrBlank()) {
                    Settings.provisioningBillingEmail = payerEmailForCheckout
                }
                withContext(Dispatchers.Main) {
                    updateState { copy(isCheckingOut = false) }
                }
                sendGlobalEvent(UiEvent.OpenUrl(paymentUrl))
            }.onFailure { error ->
                Log.w(
                    TAG,
                    "Checkout URL failed after ${SystemClock.elapsedRealtime() - startedAt}ms " +
                        "provider=${selectedProvider ?: "default"} plan=${selectedPlan.planId}",
                    error,
                )
                withContext(Dispatchers.Main) {
                    updateState {
                        copy(
                            isCheckingOut = false,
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
}

internal object BillingEmailValidator {
    private val emailRegex = Regex("^[A-Za-z0-9+_.%\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    const val cardProvider = "freekassa_card"
    const val sbpProvider = "freekassa_sbp"
    private val providersThatRequireEmail = setOf(cardProvider)
    val freeKassaProviders = listOf(cardProvider, sbpProvider)

    fun requiresPayerEmail(providerId: String?, autoRenewEnabled: Boolean = false): Boolean =
        autoRenewEnabled || (providerId != null && providerId in providersThatRequireEmail)

    fun checkoutPayerEmail(providerId: String?, email: String, autoRenewEnabled: Boolean = false): String? =
        if (requiresPayerEmail(providerId, autoRenewEnabled)) {
            email.trim().takeIf { it.isNotBlank() }
        } else {
            null
        }

    fun validationError(email: String): String? = when {
        email.isBlank() -> Application.application.getString(R.string.simple_paywall_email_required)
        !emailRegex.matches(email) -> Application.application.getString(R.string.simple_paywall_email_invalid)
        else -> null
    }
}
