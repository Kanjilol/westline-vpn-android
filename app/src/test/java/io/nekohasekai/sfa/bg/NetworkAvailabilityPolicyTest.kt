package io.nekohasekai.sfa.bg

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkAvailabilityPolicyTest {
    @Test
    fun `android 23 and newer requires validated internet`() {
        assertTrue(
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = 23,
                hasActiveNetwork = true,
                hasInternetCapability = true,
                hasValidatedCapability = true,
                legacyConnected = false,
            ),
        )
    }

    @Test
    fun `android 23 and newer rejects unvalidated internet`() {
        assertFalse(
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = 23,
                hasActiveNetwork = true,
                hasInternetCapability = true,
                hasValidatedCapability = false,
                legacyConnected = false,
            ),
        )
    }

    @Test
    fun `android 23 and newer rejects missing active network`() {
        assertFalse(
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = 23,
                hasActiveNetwork = false,
                hasInternetCapability = true,
                hasValidatedCapability = true,
                legacyConnected = false,
            ),
        )
    }

    @Test
    fun `android 21 and 22 use legacy connected state`() {
        assertTrue(
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = 22,
                hasActiveNetwork = true,
                hasInternetCapability = false,
                hasValidatedCapability = false,
                legacyConnected = true,
            ),
        )
        assertFalse(
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = 22,
                hasActiveNetwork = true,
                hasInternetCapability = false,
                hasValidatedCapability = false,
                legacyConnected = false,
            ),
        )
    }
}
