package io.nekohasekai.sfa.bg

import android.net.Network
import android.net.NetworkCapabilities
import io.nekohasekai.sfa.Application
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VpnRuntimeTelemetry {
    data class Snapshot(
        val activeNetworkType: String,
        val defaultNetworkId: String?,
        val defaultInterface: String?,
        val lastDefaultNetworkChangeAt: Long?,
        val lastResolverFailure: String?,
        val lastResolverFailureAt: Long?,
        val consecutiveResolverFailures: Int,
    )

    @Volatile
    private var defaultNetworkId: String? = null

    @Volatile
    private var defaultInterface: String? = null

    @Volatile
    private var lastDefaultNetworkChangeAt: Long? = null

    @Volatile
    private var lastResolverFailure: String? = null

    @Volatile
    private var lastResolverFailureAt: Long? = null

    @Volatile
    private var consecutiveResolverFailures: Int = 0

    @Synchronized
    fun recordDefaultNetwork(network: Network?, interfaceName: String? = null) {
        val nextId = network?.toString()
        val nextInterface = interfaceName ?: resolveInterfaceName(network)
        if (defaultNetworkId != nextId || defaultInterface != nextInterface) {
            lastDefaultNetworkChangeAt = System.currentTimeMillis()
        }
        defaultNetworkId = nextId
        defaultInterface = nextInterface
    }

    @Synchronized
    fun recordDefaultNetworkLost() {
        if (defaultNetworkId != null || defaultInterface != null) {
            lastDefaultNetworkChangeAt = System.currentTimeMillis()
        }
        defaultNetworkId = null
        defaultInterface = null
    }

    @Synchronized
    fun recordResolverSuccess() {
        consecutiveResolverFailures = 0
    }

    @Synchronized
    fun recordResolverFailure(operation: String, throwable: Throwable) {
        consecutiveResolverFailures += 1
        lastResolverFailureAt = System.currentTimeMillis()
        lastResolverFailure = buildString {
            append(operation)
            append(": ")
            append(throwable::class.java.simpleName)
            val message = throwable.message?.trim().orEmpty()
            if (message.isNotEmpty()) {
                append(": ")
                append(message)
            }
        }
    }

    fun snapshot(): Snapshot = Snapshot(
        activeNetworkType = describeNetworkType(currentActiveNetwork()),
        defaultNetworkId = defaultNetworkId,
        defaultInterface = defaultInterface,
        lastDefaultNetworkChangeAt = lastDefaultNetworkChangeAt,
        lastResolverFailure = lastResolverFailure,
        lastResolverFailureAt = lastResolverFailureAt,
        consecutiveResolverFailures = consecutiveResolverFailures,
    )

    fun dump(): String {
        val snapshot = snapshot()
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        fun formatTime(value: Long?): String = value?.let { formatter.format(Date(it)) } ?: "unknown"

        return listOf(
            "active_network_type=${snapshot.activeNetworkType}",
            "default_network_id=${snapshot.defaultNetworkId ?: "unknown"}",
            "default_interface=${snapshot.defaultInterface ?: "unknown"}",
            "last_default_network_change=${formatTime(snapshot.lastDefaultNetworkChangeAt)}",
            "last_resolver_failure=${snapshot.lastResolverFailure ?: "none"}",
            "last_resolver_failure_at=${formatTime(snapshot.lastResolverFailureAt)}",
            "consecutive_resolver_failures=${snapshot.consecutiveResolverFailures}",
        ).joinToString("\n")
    }

    private fun currentActiveNetwork(): Network? = runCatching {
        Application.connectivity.activeNetwork
    }.getOrNull()

    private fun resolveInterfaceName(network: Network?): String? = runCatching {
        network ?: return null
        Application.connectivity.getLinkProperties(network)?.interfaceName
    }.getOrNull()

    private fun describeNetworkType(network: Network?): String {
        val capabilities = runCatching {
            network?.let { Application.connectivity.getNetworkCapabilities(it) }
        }.getOrNull() ?: return if (network == null) "offline" else "unknown"

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            else -> "other"
        }
    }
}
