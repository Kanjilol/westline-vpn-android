package io.nekohasekai.sfa.compose.screen.settings

import io.nekohasekai.sfa.provisioning.FamilyMemberSummary
import io.nekohasekai.sfa.provisioning.FamilyOwnerSummary
import io.nekohasekai.sfa.provisioning.FamilyRole
import io.nekohasekai.sfa.provisioning.FamilyStatusResponse
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import io.nekohasekai.sfa.provisioning.mergeFamilyStatusIntoSnapshot
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyAccessStateTest {
    @Test
    fun `owner state exposes slots and members`() {
        val state = resolveFamilyAccessState(
            FamilyStatusResponse(
                role = FamilyRole.OWNER,
                canPay = true,
                memberSlotsUsed = 2,
                memberSlots = 3,
                familyAccessCode = "FAM-OWNER-TEST",
                subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
                members = listOf(
                    FamilyMemberSummary(
                        memberId = "family-member-1",
                        accountId = "account-alena",
                        deviceId = "device-alena",
                        displayName = "Алена",
                        deviceName = "Pixel",
                        joinedAt = 1_700_000_000_000L,
                    ),
                ),
            ),
        )

        assertEquals(FamilyAccessMode.Owner, state.mode)
        assertEquals(2, state.memberSlotsUsed)
        assertEquals(3, state.memberSlots)
        assertFalse(state.paymentBlocked)
        assertFalse(shouldShowFamilyJoinCard(state))
    }

    @Test
    fun `owner without members can enter another family key`() {
        val state = resolveFamilyAccessState(
            FamilyStatusResponse(
                role = FamilyRole.OWNER,
                canPay = true,
                memberSlotsUsed = 0,
                memberSlots = 3,
                familyAccessCode = "FAM-OWNER-TEST",
            ),
        )

        assertEquals(FamilyAccessMode.Owner, state.mode)
        assertTrue(shouldShowFamilyJoinCard(state))
        assertFalse(state.paymentBlocked)
    }

    @Test
    fun `no family state shows join card`() {
        val state = resolveFamilyAccessState(
            FamilyStatusResponse(
                role = FamilyRole.NONE,
                canPay = true,
                memberSlotsUsed = 0,
                memberSlots = 3,
            ),
        )

        assertEquals(FamilyAccessMode.None, state.mode)
        assertTrue(shouldShowFamilyJoinCard(state))
        assertFalse(state.paymentBlocked)
    }

    @Test
    fun `member state blocks payment and keeps owner name`() {
        val state = resolveFamilyAccessState(
            FamilyStatusResponse(
                role = FamilyRole.MEMBER,
                canPay = false,
                owner = FamilyOwnerSummary(
                    accountId = "account-vitalik",
                    displayName = "Виталик",
                    subscriptionStatus = RemoteSubscriptionStatus.PAYMENT_REQUIRED,
                ),
                memberSlotsUsed = 1,
                memberSlots = 3,
                subscriptionStatus = RemoteSubscriptionStatus.PAYMENT_REQUIRED,
            ),
        )

        assertEquals(FamilyAccessMode.Member, state.mode)
        assertEquals("Виталик", state.ownerDisplayName)
        assertTrue(state.paymentBlocked)
        assertFalse(state.canPay)
    }

    @Test
    fun `subscription button is blocked for family member snapshot`() {
        val snapshot = ProvisioningSnapshot(
            familyRole = FamilyRole.MEMBER,
            canPay = true,
        )

        assertTrue(shouldBlockFamilyMemberPayment(snapshot))
    }

    @Test
    fun `subscription button is available for owner snapshot`() {
        val snapshot = ProvisioningSnapshot(
            familyRole = FamilyRole.OWNER,
            canPay = true,
        )

        assertFalse(shouldBlockFamilyMemberPayment(snapshot))
    }

    @Test
    fun `family status updates shared subscription snapshot counter`() {
        val snapshot = ProvisioningSnapshot(
            subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
            familyRole = FamilyRole.OWNER,
            familyMembersUsed = 0,
            familyMemberSlots = 0,
            canPay = true,
        )
        val updated = mergeFamilyStatusIntoSnapshot(
            snapshot,
            FamilyStatusResponse(
                role = FamilyRole.OWNER,
                canPay = true,
                memberSlotsUsed = 1,
                memberSlots = 3,
                subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
            ),
        )

        assertEquals(FamilyRole.OWNER, updated.familyRole)
        assertEquals(1, updated.familyMembersUsed)
        assertEquals(3, updated.familyMemberSlots)
        assertFalse(shouldBlockFamilyMemberPayment(updated))
    }

    @Test
    fun `family dto parses backend json`() {
        val response = Json.decodeFromString<FamilyStatusResponse>(
            """
            {
              "role": "member",
              "canPay": false,
              "owner": {
                "accountId": "account-vitalik",
                "displayName": "Виталик",
                "subscriptionStatus": "active",
                "paidUntil": 1701000000000
              },
              "members": [],
              "memberSlotsUsed": 1,
              "memberSlots": 3,
              "familyAccessCode": "FAM-VITA-LINK",
              "subscriptionStatus": "active",
              "paidUntil": 1701000000000
            }
            """.trimIndent(),
        )

        assertEquals(FamilyRole.MEMBER, response.role)
        assertEquals("Виталик", response.owner?.displayName)
        assertEquals(RemoteSubscriptionStatus.ACTIVE, response.subscriptionStatus)
        assertEquals(1, response.memberSlotsUsed)
        assertEquals(3, response.memberSlots)
        assertEquals("FAM-VITA-LINK", response.familyAccessCode)
        assertFalse(response.canPay)
    }

    @Test
    fun `family dto accepts legacy accessCode as family key alias`() {
        val response = Json.decodeFromString<FamilyStatusResponse>(
            """
            {
              "role": "owner",
              "canPay": true,
              "members": [],
              "memberSlotsUsed": 0,
              "memberSlots": 3,
              "accessCode": "FAM-OLD-FIELD"
            }
            """.trimIndent(),
        )

        assertEquals(null, response.familyAccessCode)
        assertEquals("FAM-OLD-FIELD", response.accessCode)
        assertEquals("FAM-OLD-FIELD", response.familyAccessCode ?: response.accessCode)
    }
}
