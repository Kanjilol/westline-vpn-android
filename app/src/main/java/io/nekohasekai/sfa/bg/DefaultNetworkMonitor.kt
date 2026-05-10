package io.nekohasekai.sfa.bg

import android.net.Network
import android.os.Build
import android.util.Log
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.sfa.Application
import java.net.NetworkInterface

object DefaultNetworkMonitor {
    private const val TAG = "DefaultNetworkMonitor"

    var defaultNetwork: Network? = null
    private var listener: InterfaceUpdateListener? = null

    suspend fun start() {
        Log.d(TAG, "start()")
        DefaultNetworkListener.start(this) {
            defaultNetwork = it
            checkDefaultInterfaceUpdate(it)
        }
        defaultNetwork = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Application.connectivity.activeNetwork
        } else {
            DefaultNetworkListener.get()
        }
        if (defaultNetwork != null) {
            VpnRuntimeTelemetry.recordDefaultNetwork(defaultNetwork)
        }
        checkDefaultInterfaceUpdate(defaultNetwork)
    }

    suspend fun stop() {
        Log.d(TAG, "stop()")
        defaultNetwork = null
        VpnRuntimeTelemetry.recordDefaultNetworkLost()
        DefaultNetworkListener.stop(this)
    }

    suspend fun require(): Network {
        defaultNetwork?.let { return it }
        reseedActiveNetwork()?.let { return it }
        return DefaultNetworkListener.get()
    }

    fun reseedActiveNetwork(): Network? {
        val activeNetwork = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Application.connectivity.activeNetwork
        } else {
            null
        } ?: return null

        if (defaultNetwork != activeNetwork) {
            Log.d(TAG, "reseedActiveNetwork(): $defaultNetwork -> $activeNetwork")
            defaultNetwork = activeNetwork
            VpnRuntimeTelemetry.recordDefaultNetwork(activeNetwork)
            checkDefaultInterfaceUpdate(activeNetwork)
        }
        return activeNetwork
    }

    fun setListener(listener: InterfaceUpdateListener?) {
        this.listener = listener
        Log.d(TAG, "setListener(): listener=${listener != null}")
        checkDefaultInterfaceUpdate(defaultNetwork)
    }

    private fun checkDefaultInterfaceUpdate(newNetwork: Network?) {
        val listener = listener ?: return
        if (newNetwork != null) {
            val interfaceName = resolveInterfaceName(newNetwork) ?: run {
                Log.d(TAG, "checkDefaultInterfaceUpdate(): interface missing for $newNetwork")
                VpnRuntimeTelemetry.recordDefaultNetwork(newNetwork)
                return
            }
            VpnRuntimeTelemetry.recordDefaultNetwork(newNetwork, interfaceName)
            val interfaceIndex = resolveInterfaceIndex(interfaceName)
            if (interfaceIndex >= 0) {
                Log.d(TAG, "checkDefaultInterfaceUpdate(): interface=$interfaceName index=$interfaceIndex")
                listener.updateDefaultInterface(interfaceName, interfaceIndex, false, false)
            }
        } else {
            Log.d(TAG, "checkDefaultInterfaceUpdate(): network lost")
            VpnRuntimeTelemetry.recordDefaultNetworkLost()
            listener.updateDefaultInterface("", -1, false, false)
        }
    }

    private fun resolveInterfaceName(network: Network): String? {
        repeat(10) {
            val interfaceName = Application.connectivity.getLinkProperties(network)?.interfaceName
            if (!interfaceName.isNullOrBlank()) {
                return interfaceName
            }
            Thread.sleep(100)
        }
        return null
    }

    private fun resolveInterfaceIndex(interfaceName: String): Int {
        repeat(10) {
            val networkInterface = runCatching { NetworkInterface.getByName(interfaceName) }.getOrNull()
            if (networkInterface != null) {
                return networkInterface.index
            }
            Thread.sleep(100)
        }
        return -1
    }
}
