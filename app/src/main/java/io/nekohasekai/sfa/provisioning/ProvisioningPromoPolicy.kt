package io.nekohasekai.sfa.provisioning

import java.util.Locale

internal fun normalizePromoCodeInput(rawCode: String): String =
    rawCode.trim().uppercase(Locale.ROOT).replace(Regex("[\\s-]+"), "")

internal fun shouldShowDiscountPromoPrompt(
    canUseDiscountPromoCode: Boolean,
    accountId: String?,
    skippedAccountIds: Set<String>,
): Boolean =
    canUseDiscountPromoCode &&
        !accountId.isNullOrBlank() &&
        accountId !in skippedAccountIds
