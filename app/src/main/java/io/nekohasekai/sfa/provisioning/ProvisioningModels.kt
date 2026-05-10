package io.nekohasekai.sfa.provisioning

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BootstrapRequest(
    val installId: String,
    val deviceHash: String,
    val appVersion: String? = null,
    val deviceName: String? = null,
    val referralPromoCode: String? = null,
)

@Serializable
data class RestoreRequest(
    val recoveryCode: String,
    val installId: String,
    val deviceHash: String,
    val deviceName: String? = null,
)

@Serializable
data class FamilyJoinRequest(
    val familyAccessCode: String,
    val deviceName: String? = null,
)

@Serializable
data class FamilySetDisplayNameRequest(
    val displayName: String,
)

@Serializable
data class CheckoutRequest(
    val provider: String? = null,
    val planId: String? = null,
    val payerEmail: String? = null,
    val origin: CheckoutOrigin = CheckoutOrigin.MOBILE_APP,
    val discountPromoCode: String? = null,
    val autoRenew: Boolean = false,
)

@Serializable
data class PromoPreviewRequest(
    val discountPromoCode: String,
)

@Serializable
enum class CheckoutOrigin {
    @SerialName("unknown")
    UNKNOWN,

    @SerialName("mobile_app")
    MOBILE_APP,

    @SerialName("telegram_bot")
    TELEGRAM_BOT,

    @SerialName("site")
    SITE,
}

@Serializable
data class ErrorResponse(
    val error: String,
)

@Serializable
enum class RemoteSubscriptionStatus {
    @SerialName("trialing")
    TRIALING,

    @SerialName("active")
    ACTIVE,

    @SerialName("expired")
    EXPIRED,

    @SerialName("payment_required")
    PAYMENT_REQUIRED,
}

@Serializable
enum class FamilyRole {
    @SerialName("none")
    NONE,

    @SerialName("owner")
    OWNER,

    @SerialName("member")
    MEMBER,
}

enum class ProvisioningState {
    Anonymous,
    Provisioning,
    TrialActive,
    PaidActive,
    Expired,
    Restoring,
    Error,
}

@Serializable
data class BootstrapResponse(
    val accountId: String,
    val sessionToken: String,
    val recoveryCode: String,
    val remoteProfileUrl: String,
    val profileName: String,
    val subscriptionStatus: RemoteSubscriptionStatus,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
    val priceRub: Int,
    val canUseDiscountPromoCode: Boolean = false,
)

@Serializable
data class SubscriptionStatusResponse(
    val accountId: String,
    val subscriptionStatus: RemoteSubscriptionStatus,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
    val priceRub: Int,
    val profileName: String,
    val hasRecoveryCode: Boolean = true,
    val familyRole: FamilyRole = FamilyRole.NONE,
    val familyOwnerAccountId: String? = null,
    val familyOwnerDisplayName: String? = null,
    val familyMembersUsed: Int = 0,
    val familyMemberSlots: Int = 0,
    val canPay: Boolean = true,
    val canUseDiscountPromoCode: Boolean = false,
)

@Serializable
data class SubscriptionManagementResponse(
    val accountId: String,
    val subscriptionStatus: RemoteSubscriptionStatus,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
    val priceRub: Int,
    val canPay: Boolean = true,
    val autoRenew: RecurringSubscriptionSummary? = null,
)

@Serializable
data class RecurringSubscriptionSummary(
    val status: RecurringSubscriptionStatus,
    val provider: String,
    val customerEmail: String,
    val nextChargeAt: Long? = null,
    val nextAmountRub: Int? = null,
    val nextPlanId: String? = null,
    val disabledAt: Long? = null,
)

@Serializable
enum class RecurringSubscriptionStatus {
    @SerialName("pending_activation")
    PENDING_ACTIVATION,

    @SerialName("active")
    ACTIVE,

    @SerialName("disabled")
    DISABLED,

    @SerialName("failed")
    FAILED,
}

@Serializable
data class FamilyStatusResponse(
    val role: FamilyRole,
    val canPay: Boolean,
    val owner: FamilyOwnerSummary? = null,
    val members: List<FamilyMemberSummary> = emptyList(),
    val memberSlotsUsed: Int = 0,
    val memberSlots: Int = 0,
    val familyAccessCode: String? = null,
    val accessCode: String? = familyAccessCode,
    val subscriptionStatus: RemoteSubscriptionStatus? = null,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
)

@Serializable
data class FamilyOwnerSummary(
    val accountId: String,
    val displayName: String,
    val subscriptionStatus: RemoteSubscriptionStatus,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
)

@Serializable
data class FamilyMemberSummary(
    val memberId: String,
    val accountId: String,
    val deviceId: String? = null,
    val displayName: String,
    val deviceName: String? = null,
    val joinedAt: Long,
    val lastSeenAt: Long? = null,
)

@Serializable
data class BillingPlan(
    val planId: String,
    val title: String,
    val months: Int,
    val priceRub: Int,
    val monthlyEquivalentRub: Int,
    val badgeText: String? = null,
    val isRecommended: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
data class BillingPlansResponse(
    val plans: List<BillingPlan> = emptyList(),
    val providers: List<CheckoutProvider> = emptyList(),
    val canUseDiscountPromoCode: Boolean = false,
)

@Serializable
data class BillingPromoPreviewResponse(
    val discountPromoCode: String,
    val discountPercent: Int,
    val plans: List<BillingPlanPromoPreview> = emptyList(),
)

@Serializable
data class BillingPlanPromoPreview(
    val planId: String,
    val originalPriceRub: Int,
    val discountAmountRub: Int,
    val finalPriceRub: Int,
    val originalMonthlyEquivalentRub: Int,
    val finalMonthlyEquivalentRub: Int,
)

@Serializable
data class TelegramBotLinkResponse(
    val startUrl: String,
    val expiresAt: Long,
)

@Serializable
data class CheckoutResponse(
    val paymentId: String,
    val provider: String,
    val amountRub: Int,
    val kind: CheckoutKind = CheckoutKind.URL,
    val paymentUrl: String? = null,
)

@Serializable
data class CheckoutProvider(
    val provider: String,
    val title: String,
    val checkoutKind: CheckoutKind,
    val recommended: Boolean = false,
)

@Serializable
enum class CheckoutKind {
    @SerialName("url")
    URL,

    @SerialName("telegram_stars")
    TELEGRAM_STARS,
}

data class ProvisioningSnapshot(
    val state: ProvisioningState = ProvisioningState.Anonymous,
    val accountId: String? = null,
    val profileName: String? = null,
    val remoteProfileUrl: String? = null,
    val subscriptionStatus: RemoteSubscriptionStatus? = null,
    val trialEndsAt: Long? = null,
    val paidUntil: Long? = null,
    val priceRub: Int = 200,
    val hasRecoveryCode: Boolean = false,
    val familyRole: FamilyRole = FamilyRole.NONE,
    val familyOwnerDisplayName: String? = null,
    val familyMembersUsed: Int = 0,
    val familyMemberSlots: Int = 0,
    val canPay: Boolean = true,
    val canUseDiscountPromoCode: Boolean = false,
    val lastError: String? = null,
)
