package io.nekohasekai.sfa.compose.screen.settings

import io.nekohasekai.sfa.provisioning.FamilyRole
import io.nekohasekai.sfa.provisioning.FamilyStatusResponse
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus

enum class FamilyAccessMode {
    None,
    Owner,
    Member,
}

data class FamilyAccessState(
    val mode: FamilyAccessMode,
    val canPay: Boolean,
    val ownerDisplayName: String?,
    val memberSlotsUsed: Int,
    val memberSlots: Int,
    val subscriptionStatus: RemoteSubscriptionStatus?,
    val paymentBlocked: Boolean,
)

fun resolveFamilyAccessState(status: FamilyStatusResponse?): FamilyAccessState {
    val mode = when (status?.role) {
        FamilyRole.OWNER -> FamilyAccessMode.Owner
        FamilyRole.MEMBER -> FamilyAccessMode.Member
        FamilyRole.NONE,
        null -> FamilyAccessMode.None
    }
    return FamilyAccessState(
        mode = mode,
        canPay = status?.canPay ?: true,
        ownerDisplayName = status?.owner?.displayName,
        memberSlotsUsed = status?.memberSlotsUsed?.coerceAtLeast(0) ?: 0,
        memberSlots = status?.memberSlots?.coerceAtLeast(0) ?: 0,
        subscriptionStatus = status?.subscriptionStatus,
        paymentBlocked = mode == FamilyAccessMode.Member || status?.canPay == false,
    )
}

fun shouldBlockFamilyMemberPayment(snapshot: ProvisioningSnapshot): Boolean =
    snapshot.familyRole == FamilyRole.MEMBER || !snapshot.canPay

fun shouldShowFamilyJoinCard(state: FamilyAccessState): Boolean =
    state.mode == FamilyAccessMode.None ||
        (state.mode == FamilyAccessMode.Owner && state.memberSlotsUsed == 0)
