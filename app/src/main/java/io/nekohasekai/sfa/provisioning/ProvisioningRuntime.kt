package io.nekohasekai.sfa.provisioning

internal enum class ProvisioningStatusCopy {
    TrialUntil,
    TrialActive,
    PaidUntil,
    PaidActive,
    PaymentRequired,
    Expired,
    Anonymous,
    Provisioning,
    Restoring,
    Error,
    RestoreOnlyUntil,
    RestoreOnlyActive,
    RestoreOnlyExpired,
    RestoreOnlyWaitingForCode,
}

internal data class ProvisioningStatusPresentation(
    val copy: ProvisioningStatusCopy,
    val untilMillis: Long? = null,
)

internal enum class BootAutoStartAction {
    Start,
    SkipKeepFlag,
    SkipClearFlag,
}

internal fun resolveProvisioningStatusPresentation(
    snapshot: ProvisioningSnapshot,
    restoreOnlyVariant: Boolean,
): ProvisioningStatusPresentation {
    if (restoreOnlyVariant) {
        val expiresAt = snapshot.paidUntil ?: snapshot.trialEndsAt
        return when (snapshot.state) {
            ProvisioningState.TrialActive,
            ProvisioningState.PaidActive,
            -> ProvisioningStatusPresentation(
                copy = if (expiresAt != null) {
                    ProvisioningStatusCopy.RestoreOnlyUntil
                } else {
                    ProvisioningStatusCopy.RestoreOnlyActive
                },
                untilMillis = expiresAt,
            )

            ProvisioningState.Expired ->
                ProvisioningStatusPresentation(ProvisioningStatusCopy.RestoreOnlyExpired)

            ProvisioningState.Anonymous ->
                ProvisioningStatusPresentation(ProvisioningStatusCopy.RestoreOnlyWaitingForCode)

            ProvisioningState.Provisioning ->
                ProvisioningStatusPresentation(ProvisioningStatusCopy.Provisioning)

            ProvisioningState.Restoring ->
                ProvisioningStatusPresentation(ProvisioningStatusCopy.Restoring)

            ProvisioningState.Error ->
                ProvisioningStatusPresentation(ProvisioningStatusCopy.Error)
        }
    }

    return when (snapshot.state) {
        ProvisioningState.TrialActive -> ProvisioningStatusPresentation(
            copy = if (snapshot.trialEndsAt != null) {
                ProvisioningStatusCopy.TrialUntil
            } else {
                ProvisioningStatusCopy.TrialActive
            },
            untilMillis = snapshot.trialEndsAt,
        )

        ProvisioningState.PaidActive -> ProvisioningStatusPresentation(
            copy = if (snapshot.paidUntil != null) {
                ProvisioningStatusCopy.PaidUntil
            } else {
                ProvisioningStatusCopy.PaidActive
            },
            untilMillis = snapshot.paidUntil,
        )

        ProvisioningState.Expired -> ProvisioningStatusPresentation(
            copy = if (snapshot.subscriptionStatus == RemoteSubscriptionStatus.PAYMENT_REQUIRED) {
                ProvisioningStatusCopy.PaymentRequired
            } else {
                ProvisioningStatusCopy.Expired
            },
        )

        ProvisioningState.Anonymous ->
            ProvisioningStatusPresentation(ProvisioningStatusCopy.Anonymous)

        ProvisioningState.Provisioning ->
            ProvisioningStatusPresentation(ProvisioningStatusCopy.Provisioning)

        ProvisioningState.Restoring ->
            ProvisioningStatusPresentation(ProvisioningStatusCopy.Restoring)

        ProvisioningState.Error ->
            ProvisioningStatusPresentation(ProvisioningStatusCopy.Error)
    }
}

internal fun hasActiveProvisionedAccess(snapshot: ProvisioningSnapshot): Boolean =
    snapshot.state == ProvisioningState.TrialActive || snapshot.state == ProvisioningState.PaidActive

internal fun requiresEntitlementStop(snapshot: ProvisioningSnapshot): Boolean =
    snapshot.state == ProvisioningState.Expired ||
        snapshot.state == ProvisioningState.Anonymous

internal fun resolveBootAutoStartAction(
    startedByUser: Boolean,
    snapshot: ProvisioningSnapshot?,
    refreshFailed: Boolean,
): BootAutoStartAction {
    if (!startedByUser) {
        return BootAutoStartAction.SkipKeepFlag
    }
    if (refreshFailed || snapshot == null) {
        return BootAutoStartAction.SkipKeepFlag
    }
    return when {
        hasActiveProvisionedAccess(snapshot) -> BootAutoStartAction.Start
        requiresEntitlementStop(snapshot) -> BootAutoStartAction.SkipClearFlag
        else -> BootAutoStartAction.SkipKeepFlag
    }
}

internal fun shouldAttemptSessionRepair(
    normalizedCode: String,
    currentRecoveryCode: String?,
    hasSessionToken: Boolean,
): Boolean =
    normalizedCode.isNotBlank() &&
        currentRecoveryCode != null &&
        normalizedCode == currentRecoveryCode &&
        hasSessionToken
