package io.nekohasekai.sfa.bg

import android.net.NetworkCapabilities
import android.os.Build
import io.nekohasekai.sfa.Application

object NetworkAvailability {
    fun hasUsableInternet(): Boolean {
        val connectivity = Application.connectivity
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val activeNetwork = connectivity.activeNetwork ?: return false
            val capabilities = connectivity.getNetworkCapabilities(activeNetwork) ?: return false
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = Build.VERSION.SDK_INT,
                hasActiveNetwork = true,
                hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                hasValidatedCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                legacyConnected = false,
            )
        } else {
            @Suppress("DEPRECATION")
            val isConnected = connectivity.activeNetworkInfo?.isConnected == true
            NetworkAvailabilityPolicy.hasUsableInternet(
                sdkInt = Build.VERSION.SDK_INT,
                hasActiveNetwork = isConnected,
                hasInternetCapability = false,
                hasValidatedCapability = false,
                legacyConnected = isConnected,
            )
        }
    }
}

internal object NetworkAvailabilityPolicy {
    fun hasUsableInternet(
        sdkInt: Int,
        hasActiveNetwork: Boolean,
        hasInternetCapability: Boolean,
        hasValidatedCapability: Boolean,
        legacyConnected: Boolean,
    ): Boolean =
        if (sdkInt >= Build.VERSION_CODES.M) {
            hasActiveNetwork && hasInternetCapability && hasValidatedCapability
        } else {
            legacyConnected
        }
}
